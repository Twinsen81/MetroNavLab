#!/usr/bin/env bash
# Verify that the mobile-mcp MCP server is registered and reachable before
# the skill drives any device interaction. Exits non-zero with an actionable
# message on failure; silent on success.
#
# Why this exists: without mobile-mcp, every mcp__mobile-mcp__* call in the
# skill body fails mid-flow with a generic tool-not-found error. Catching
# the missing-server case up front gives the user a copy-pasteable fix
# before the build/install/launch work in `/run` happens.

set -e

output=$(claude mcp list 2>&1 || true)

if ! echo "$output" | grep -q '^mobile-mcp:'; then
    cat >&2 <<'EOF'
mobile-mcp is not registered for this Claude Code session.

Register it:
  claude mcp add mobile-mcp -- npx -y @mobilenext/mobile-mcp@latest

Then restart this Claude Code session — MCP tools only load at startup.
EOF
    exit 1
fi

if ! echo "$output" | grep -q '^mobile-mcp:.*Connected'; then
    cat >&2 <<'EOF'
mobile-mcp is registered but not connected. Run `claude mcp list` to see
the connection error, then either:

  - Try the npx fetch manually:
      npx -y @mobilenext/mobile-mcp@latest --version
  - Re-add the server:
      claude mcp remove mobile-mcp
      claude mcp add mobile-mcp -- npx -y @mobilenext/mobile-mcp@latest

Restart the Claude Code session after re-adding.
EOF
    exit 1
fi
