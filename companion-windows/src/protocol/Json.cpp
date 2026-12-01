#include "Json.h"

#include <charconv>
#include <cmath>
#include <cstdio>

namespace pisar::json {

bool Value::number(double& out) const {
    if (auto p = std::get_if<std::int64_t>(&v)) { out = static_cast<double>(*p); return true; }
    if (auto p = std::get_if<std::uint64_t>(&v)) { out = static_cast<double>(*p); return true; }
    if (auto p = std::get_if<float>(&v)) { out = *p; return true; }
    if (auto p = std::get_if<double>(&v)) { out = *p; return true; }
    return false;
}

bool Value::integer(std::int64_t& out) const {
    if (auto p = std::get_if<std::int64_t>(&v)) { out = *p; return true; }
    if (auto p = std::get_if<std::uint64_t>(&v)) {
        if (*p > static_cast<std::uint64_t>(INT64_MAX)) return false;
        out = static_cast<std::int64_t>(*p);
        return true;
    }
    return false;
}

namespace {

// What Swift's JSONEncoder escapes: the quote, the backslash and control characters; not the slash
// (`.withoutEscapingSlashes`), and not anything above ASCII, which goes out as UTF-8.
void writeString(const std::string& s, std::string& out) {
    out += '"';
    for (unsigned char c : s) {
        switch (c) {
        case '"': out += "\\\""; break;
        case '\\': out += "\\\\"; break;
        case '\n': out += "\\n"; break;
        case '\r': out += "\\r"; break;
        case '\t': out += "\\t"; break;
        case '\b': out += "\\b"; break;
        case '\f': out += "\\f"; break;
        default:
            if (c < 0x20) {
                char buf[8];
                std::snprintf(buf, sizeof buf, "\\u%04x", c);
                out += buf;
            } else {
                out += static_cast<char>(c);
            }
        }
    }
    out += '"';
}

template <typename F>
void writeFloat(F f, std::string& out) {
    if (!std::isfinite(f)) { out += "null"; return; }
    // The shortest text that reads back as the same value: "0.5", "1", "0.1" for Float(0.1), as Swift writes.
    char buf[64];
    auto r = std::to_chars(buf, buf + sizeof buf, f);
    out.append(buf, r.ptr);
}

void writeValue(const Value& value, std::string& out) {
    std::visit(
        [&](const auto& x) {
            using T = std::decay_t<decltype(x)>;
            if constexpr (std::is_same_v<T, std::nullptr_t>) out += "null";
            else if constexpr (std::is_same_v<T, bool>) out += x ? "true" : "false";
            else if constexpr (std::is_same_v<T, std::int64_t> || std::is_same_v<T, std::uint64_t>) out += std::to_string(x);
            else if constexpr (std::is_same_v<T, float> || std::is_same_v<T, double>) writeFloat(x, out);
            else if constexpr (std::is_same_v<T, std::string>) writeString(x, out);
            else if constexpr (std::is_same_v<T, Array>) {
                out += '[';
                for (size_t i = 0; i < x.size(); ++i) {
                    if (i) out += ',';
                    writeValue(x[i], out);
                }
                out += ']';
            } else if constexpr (std::is_same_v<T, Object>) {
                out += '{';
                bool first = true;
                for (const auto& [k, val] : x) {
                    if (!first) out += ',';
                    first = false;
                    writeString(k, out);
                    out += ':';
                    writeValue(val, out);
                }
                out += '}';
            }
        },
        value.v);
}

struct Parser {
    const std::string& s;
    size_t i = 0;

    [[noreturn]] void fail(const char* what) const {
        throw ParseError(std::string(what) + " at " + std::to_string(i));
    }

    void ws() {
        while (i < s.size() && (s[i] == ' ' || s[i] == '\t' || s[i] == '\n' || s[i] == '\r')) ++i;
    }

    char peek() {
        ws();
        if (i >= s.size()) fail("unexpected end");
        return s[i];
    }

    void expect(char c) {
        if (peek() != c) fail("unexpected character");
        ++i;
    }

    static void appendUtf8(std::uint32_t cp, std::string& out) {
        if (cp < 0x80) out += static_cast<char>(cp);
        else if (cp < 0x800) {
            out += static_cast<char>(0xC0 | (cp >> 6));
            out += static_cast<char>(0x80 | (cp & 0x3F));
        } else if (cp < 0x10000) {
            out += static_cast<char>(0xE0 | (cp >> 12));
            out += static_cast<char>(0x80 | ((cp >> 6) & 0x3F));
            out += static_cast<char>(0x80 | (cp & 0x3F));
        } else {
            out += static_cast<char>(0xF0 | (cp >> 18));
            out += static_cast<char>(0x80 | ((cp >> 12) & 0x3F));
            out += static_cast<char>(0x80 | ((cp >> 6) & 0x3F));
            out += static_cast<char>(0x80 | (cp & 0x3F));
        }
    }

    std::uint32_t hex4() {
        if (i + 4 > s.size()) fail("short \\u escape");
        std::uint32_t cp = 0;
        for (int k = 0; k < 4; ++k) {
            char c = s[i++];
            cp <<= 4;
            if (c >= '0' && c <= '9') cp |= c - '0';
            else if (c >= 'a' && c <= 'f') cp |= c - 'a' + 10;
            else if (c >= 'A' && c <= 'F') cp |= c - 'A' + 10;
            else fail("bad \\u escape");
        }
        return cp;
    }

    std::string str() {
        expect('"');
        std::string out;
        while (true) {
            if (i >= s.size()) fail("unterminated string");
            char c = s[i++];
            if (c == '"') return out;
            if (c != '\\') { out += c; continue; }
            if (i >= s.size()) fail("unterminated escape");
            char e = s[i++];
            switch (e) {
            case '"': out += '"'; break;
            case '\\': out += '\\'; break;
            case '/': out += '/'; break;
            case 'b': out += '\b'; break;
            case 'f': out += '\f'; break;
            case 'n': out += '\n'; break;
            case 'r': out += '\r'; break;
            case 't': out += '\t'; break;
            case 'u': {
                std::uint32_t cp = hex4();
                if (cp >= 0xD800 && cp < 0xDC00 && i + 6 <= s.size() && s[i] == '\\' && s[i + 1] == 'u') {
                    i += 2;
                    std::uint32_t lo = hex4();
                    cp = 0x10000 + ((cp - 0xD800) << 10) + (lo - 0xDC00);
                }
                appendUtf8(cp, out);
                break;
            }
            default: fail("bad escape");
            }
        }
    }

    Value number() {
        size_t start = i;
        if (s[i] == '-') ++i;
        bool fraction = false;
        while (i < s.size()) {
            char c = s[i];
            if (c >= '0' && c <= '9') { ++i; continue; }
            if (c == '.' || c == 'e' || c == 'E' || c == '+' || c == '-') { fraction = true; ++i; continue; }
            break;
        }
        const char* b = s.data() + start;
        const char* e = s.data() + i;
        if (!fraction) {
            std::int64_t n;
            if (std::from_chars(b, e, n).ec == std::errc()) return Value(n);
            std::uint64_t u;
            if (std::from_chars(b, e, u).ec == std::errc()) return Value(u);
        }
        double d;
        if (std::from_chars(b, e, d).ec != std::errc()) fail("bad number");
        return Value(d);
    }

    Value value() {
        char c = peek();
        if (c == '{') {
            ++i;
            Object o;
            if (peek() == '}') { ++i; return Value(std::move(o)); }
            while (true) {
                std::string k = str();
                expect(':');
                o[k] = value();
                char n = peek();
                ++i;
                if (n == '}') return Value(std::move(o));
                if (n != ',') fail("expected , or }");
            }
        }
        if (c == '[') {
            ++i;
            Array a;
            if (peek() == ']') { ++i; return Value(std::move(a)); }
            while (true) {
                a.push_back(value());
                char n = peek();
                ++i;
                if (n == ']') return Value(std::move(a));
                if (n != ',') fail("expected , or ]");
            }
        }
        if (c == '"') return Value(str());
        if (s.compare(i, 4, "true") == 0) { i += 4; return Value(true); }
        if (s.compare(i, 5, "false") == 0) { i += 5; return Value(false); }
        if (s.compare(i, 4, "null") == 0) { i += 4; return Value(nullptr); }
        if (c == '-' || (c >= '0' && c <= '9')) return number();
        fail("unexpected character");
    }
};

}  // namespace

std::string write(const Value& value) {
    std::string out;
    writeValue(value, out);
    return out;
}

Value parse(const std::string& text) {
    Parser p{text};
    Value v = p.value();
    p.ws();
    if (p.i != text.size()) p.fail("trailing characters");
    return v;
}

}  // namespace pisar::json
