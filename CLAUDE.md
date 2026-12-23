# Notes for Claude Code (alarm)

## Version numbers (owner's standing order, all repositories)
Every release is exactly **one step** above the release before it, however big the change is. Never skip or jump.
- **Stable:** the last number goes up by one: `1.1.1`, `1.1.2`, ... `1.1.9`, and after 9 comes `1.2.0` (after `1.9.9` comes `2.0.0`).
- **Beta (pre-release):** also one step at a time, written as one more digit behind the last stable: after `1.2.0` come
  `1.2.01`, `1.2.02`, ...; after `1.2.1` come `1.2.11`, `1.2.12`, ...
- The stable after some betas is one step above the last **stable**: `1.2.0`, `1.2.01`, `1.2.02`, then `1.2.1` (not `1.3.0`).
- Before you choose a number, look up the newest release and the newest stable, and count from them.
