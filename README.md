# McelentBairdrop

Custom Paper plugin for Mcelent with a GUI-driven airdrop/event editor.

## Target
- Paper 1.21.11
- Java 21
- Main command: `/mb`

## Planned workflow
1. `/mb` opens a GUI with **Create airdrop** and **Manage airdrops**.
2. Create mode asks the administrator to break the target block (for example, a chest).
3. The plugin stores the selected world and block coordinates.
4. The administrator enters an airdrop name in chat.
5. The administrator configures the delay before opening and the reward items.
6. Manage mode allows an airdrop to be started, stopped, edited, or deleted.
7. When the timer ends, a configurable cinematic effect plays and the rewards are scattered as item entities for players to collect.

## Planned feature set
- Multiple named airdrops and timed events.
- GUI item editor with reward amount and drop chance.
- Configurable opening effects, particles, and sounds.
- Persistent storage across restarts.
- Safe visual opening effect (no destructive world explosion).

## Build
Run `mvn package`. The plugin JAR will be created in `target/`.
