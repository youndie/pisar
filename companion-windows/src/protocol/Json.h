#pragma once

// The JSON a control frame carries (endpoint-companion-protocol, "Framing"): one object, flat but for the
// arrays of sources and inputs. Objects keep their keys sorted, so what this writes is what the macOS
// companion's JSONEncoder writes with `.sortedKeys` and `.withoutEscapingSlashes`, byte for byte.

#include <cstdint>
#include <map>
#include <memory>
#include <stdexcept>
#include <string>
#include <variant>
#include <vector>

namespace pisar::json {

struct Value;
using Array = std::vector<Value>;
using Object = std::map<std::string, Value>;

struct Value {
    // An integer keeps its exact text; a float is written in its shortest form, as Swift writes a Float.
    std::variant<std::nullptr_t, bool, std::int64_t, std::uint64_t, float, double, std::string, Array, Object> v;

    Value() : v(nullptr) {}
    Value(std::nullptr_t) : v(nullptr) {}
    Value(bool b) : v(b) {}
    Value(int i) : v(static_cast<std::int64_t>(i)) {}
    Value(std::int64_t i) : v(i) {}
    Value(std::uint64_t u) : v(u) {}
    Value(float f) : v(f) {}
    Value(double d) : v(d) {}
    Value(const char* s) : v(std::string(s)) {}
    Value(std::string s) : v(std::move(s)) {}
    Value(Array a) : v(std::move(a)) {}
    Value(Object o) : v(std::move(o)) {}

    const Object* object() const { return std::get_if<Object>(&v); }
    const Array* array() const { return std::get_if<Array>(&v); }
    const std::string* string() const { return std::get_if<std::string>(&v); }
    const bool* boolean() const { return std::get_if<bool>(&v); }
    /// Any number as a double; nullptr for anything else.
    bool number(double& out) const;
    /// An integer that fits in int64; false for a fraction or anything else.
    bool integer(std::int64_t& out) const;
};

struct ParseError : std::runtime_error {
    using std::runtime_error::runtime_error;
};

std::string write(const Value& value);
Value parse(const std::string& text);

}  // namespace pisar::json
