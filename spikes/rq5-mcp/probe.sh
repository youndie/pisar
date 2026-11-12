#!/bin/bash
# RQ5's refusals and handshake, at the protocol level, against a running spike.
#
#   ./probe.sh <state dir> [port]
#
# Prints one line per case: what was sent, the HTTP status, and the start of the answer. The token
# is read from <state>/token and never printed. Exit status 1 when any case answers other than it
# must, so the probe can fail.
set -u
state=$1
port=${2:-54329}
token=$(cat "$state/token")
base="http://127.0.0.1:$port"
accept='Accept: application/json, text/event-stream'
json='Content-Type: application/json'
init='{"jsonrpc":"2.0","id":1,"method":"initialize","params":{"protocolVersion":"%s","capabilities":{},"clientInfo":{"name":"probe.sh","version":"0"}}}'
list='{"jsonrpc":"2.0","id":2,"method":"tools/list","params":{}}'
call='{"jsonrpc":"2.0","id":3,"method":"tools/call","params":{"name":"get_transcript","arguments":{"meeting_id":"m-0001"}}}'
failed=0

# curl_case <name> <expected status regex> <curl args...>
curl_case() {
  local name=$1 want=$2; shift 2
  local out code body
  out=$(curl -s -o /dev/stdout -w '\n%{http_code}' --max-time 5 "$@" 2>/dev/null)
  code=$(printf '%s' "$out" | tail -n1)
  body=$(printf '%s' "$out" | sed '$d' | tr -d '\r' | tr '\n' ' ' | cut -c1-160)
  local mark=ok
  if ! [[ $code =~ ^($want)$ ]]; then mark=FAIL; failed=1; fi
  printf '%-4s %-46s %s  %s\n' "$mark" "$name" "$code" "$body"
}

echo "# handshake and tools, with the token"
for v in 2025-11-25 2025-06-18 2025-03-26 2026-07-28; do
  curl_case "initialize asking $v" 200 -X POST "$base/mcp" -H "$accept" -H "$json" \
    -H "Authorization: Bearer $token" --data "$(printf "$init" "$v")"
done
curl_case "tools/list" 200 -X POST "$base/mcp" -H "$accept" -H "$json" -H "Authorization: Bearer $token" --data "$list"
curl_case "tools/call get_transcript" 200 -X POST "$base/mcp" -H "$accept" -H "$json" -H "Authorization: Bearer $token" --data "$call"

echo "# the token"
curl_case "no Authorization" 401 -X POST "$base/mcp" -H "$accept" -H "$json" --data "$list"
curl_case "wrong token" 401 -X POST "$base/mcp" -H "$accept" -H "$json" -H "Authorization: Bearer nope" --data "$list"
curl_case "token without Bearer" 401 -X POST "$base/mcp" -H "$accept" -H "$json" -H "Authorization: $token" --data "$list"
for p in "//mcp" "/%6Dcp" "/mcp/" "/./mcp" "/MCP"; do
  curl_case "no token, path $p" "401|404|400" --path-as-is -X POST "$base$p" -H "$accept" -H "$json" --data "$list"
done

echo "# Host and Origin, with a valid token"
curl_case "Host evil.example" 400 -X POST "$base/mcp" -H "$accept" -H "$json" -H "Authorization: Bearer $token" -H "Host: evil.example" --data "$list"
curl_case "Origin http://evil.example" "4[0-9][0-9]" -X POST "$base/mcp" -H "$accept" -H "$json" -H "Authorization: Bearer $token" -H "Origin: http://evil.example" --data "$list"
curl_case "Origin http://localhost:3000 (another local app)" "4[0-9][0-9]" -X POST "$base/mcp" -H "$accept" -H "$json" -H "Authorization: Bearer $token" -H "Origin: http://localhost:3000" --data "$list"
curl_case "Origin null" "4[0-9][0-9]" -X POST "$base/mcp" -H "$accept" -H "$json" -H "Authorization: Bearer $token" -H "Origin: null" --data "$list"

echo "# a peer that is not loopback"
lan=$(ipconfig getifaddr en0 2>/dev/null || true)
if [ -n "$lan" ]; then
  # 000 is curl's code for "no HTTP answer": the connection was refused before HTTP began.
  curl_case "connect to this Mac's LAN address" 000 -X POST "http://$lan:$port/mcp" -H "$accept" -H "$json" -H "Authorization: Bearer $token" --data "$list"
else
  echo "skip no LAN address on en0"
fi
lsof -nP -iTCP:"$port" -sTCP:LISTEN 2>/dev/null | awk 'NR>1 {print "listen " $9}'

exit $failed
