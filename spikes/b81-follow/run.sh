#!/bin/bash
# B-81's demo: the demo call replayed through the product's live layer and MCP server, followed by two
# agents at once — one polling get_live_transcript, one waiting with wait_for_lines.
#
#   run.sh <work dir outside the repository> [model]
#
# The work dir gets the audio, the server's logs and token, and each agent's stamped stream-json.
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
work=${1:?a work directory outside the repository}; model=${2:-sonnet}
mkdir -p "$work"
# An agent that cannot reach its model still connects to MCP and ends at once: check before the call starts.
claude auth status 2>/dev/null | grep -q '"loggedIn": true' || { echo "claude is not signed in: run claude auth login" >&2; exit 1; }
[ -f "$work/audio/call.wav" ] || python3 "$here/make-audio.py" "$work/audio"
port=54381
rm -rf "$work/server"
(cd "$here/../.." && ./gradlew -q :app:demoCall -Pcall="$work/audio/call.wav" -Pmic="$work/audio/mic.wav" \
  -Pout="$work/server" -Pport=$port > "$work/server.log" 2>&1) &
demo=$!
for _ in $(seq 120); do [ -f "$work/server/started" ] && break; sleep 1; done
[ -f "$work/server/started" ] || { echo "the demo call did not start" >&2; cat "$work/server.log"; exit 1; }
id=$(cat "$work/server/meeting-id")
python3 - "$work" "$port" <<'PY'
import json, sys, pathlib
work, port = pathlib.Path(sys.argv[1]), sys.argv[2]
token = (work / "server/token").read_text().strip()
cfg = {"mcpServers": {"pisar": {"type": "http", "url": f"http://127.0.0.1:{port}/mcp",
                                "headers": {"Authorization": f"Bearer {token}"}}}}
(work / "mcp.json").write_text(json.dumps(cfg))
PY
prompt() { # $1 = the tool, $2 = how to call it
  cat <<P
A meeting is being recorded right now, and pisar serves it over MCP. Follow it live until it ends.
Meeting id: $id. Use the tool $1: $2 Start with since=-1, and after every answer pass its last_index as since.
Each time new lines arrive, write one short line (at most 15 words) on what was just said.
Keep going while state is "recording". When state is no longer "recording", read once more to collect any
remaining lines, then write a three-sentence summary of the meeting with the decisions made, and stop.
P
}
agent() { # $1 = arm name, $2 = allowed tool, $3 = the other tool, $4 = how to call it
  (cd "$work" && claude -p "$(prompt "$2" "$4")" --model "$model" --mcp-config "$work/mcp.json" --strict-mcp-config \
    --tools "" --allowedTools "mcp__pisar__$2" --disallowedTools "mcp__pisar__$3" --max-turns 600 \
    --output-format stream-json --verbose 2> "$work/$1.err" | python3 "$here/stamp.py" > "$work/$1.jsonl") &
}
agent poll get_live_transcript wait_for_lines "call it again as soon as it answers."
poll=$!
agent wait wait_for_lines get_live_transcript "it holds the request until a line comes, up to timeout_seconds (pass 20)."
waitarm=$!
wait $poll $waitarm || true
wait $demo || true
echo "B81 RUN DONE: $work"
