<img src="assets/icon.png" alt="UniversalAdmin TAB" width="96" align="right">

# UniversalAdmin TAB

[![Build](https://github.com/universaladmin-mc/universaladmin-tab/actions/workflows/build.yml/badge.svg)](https://github.com/universaladmin-mc/universaladmin-tab/actions/workflows/build.yml)
[![License](https://img.shields.io/badge/license-GPL--3.0-blue.svg)](LICENSE)
[![Modrinth](https://img.shields.io/badge/Modrinth-universaladmin--tab-00AF5C)](https://modrinth.com/plugin/universaladmin-tab)

The tab list and the name tags of
[TAB](https://modrinth.com/plugin/tab-was-taken) follow UniversalAdmin's nicks,
vanish and staff mode, so they do not give your staff away.

An official extension for
[UniversalAdmin](https://github.com/universaladmin-mc/UniversalAdmin), the free
all-in-one admin plugin for Paper.

## What it does

- **Nicks:** a nicked admin would still carry the prefix of their rank and stand
  at the top of the list. The extension shows them in an ordinary TAB group,
  under the nick and in the place of the nick, with the name tag to match.
- **Vanish:** TAB treats vanished players as vanished, in its player counts,
  layouts and name tags. Staff who see them get ` [V]` behind the name.
- **Staff mode:** ` [Staff]` behind the name of players in staff mode.

## Requirements

| | Supported versions |
|---|---|
| Paper | 1.21.7 - 1.21.11, 26.1.1 - 26.4.1 |
| Java | the one your Paper version needs (21 or newer) |
| UniversalAdmin | 1.7 or newer |
| TAB | 6 or newer |

Tried on Paper 1.21.11 and 26.4.1 with TAB 6.3.0. Purpur is built on Paper and
can run it, too, but is not tested. Spigot, CraftBukkit and Folia are not
supported.

## Installation

1. Put `universaladmin-tab-<version>.jar` from
   [Modrinth](https://modrinth.com/plugin/universaladmin-tab) or the
   [releases](https://github.com/universaladmin-mc/universaladmin-tab/releases)
   next to UniversalAdmin and TAB into `plugins/`.
2. Restart the server. `/admin modules` lists the extension.

In a network, install it on every server that has TAB. It does not run on the
proxy.

UniversalAdmin 1.6 or newer looks for new versions of the extension along with
its own.

## Settings

In `/admin` → **Settings** → **tab**, or under `tab:` in UniversalAdmin's
`config.yml`.

| Setting | Default | Meaning |
|---|---|---|
| `tab.nick-group` | `default` | The TAB group nicked players are shown in; empty: their own |
| `tab.vanish-marker` | ` &7[V]` | Behind the name of vanished players; empty: none |
| `tab.staff-mode-marker` | ` &c[Staff]` | Behind the name of players in staff mode; empty: none |
| `tab.markers-on-name-tags` | `true` | The markers also stand on the name tag |

There are no commands and no permissions.

## Good to know

- Values for a single player in TAB's `users.yml` win over the group for nicks.
  Do not give staff who use nicks a prefix there.
- While somebody is nicked, TAB's placeholder `%player%` is the nick, wherever
  you use it: in the sorting and the names of the scoreboard teams, but also in
  a header that greets the player.
- Leave `tablist-name-formatting` on if you use TAB's layout. Without it, the
  layout shows the name a player has joined with, and that can be the real one.
- A nick does not hide somebody from modified clients: the UUID stays the same
  and leads to the account, and so does the skin if they keep their own.
  Whoever is online when a nick begins or ends can tell by the UUID who it is.
- TAB learns of a nick within half a second, and only then changes the team name
  and the rank. For somebody who joins with a nick it is one tick, in which TAB
  shows them with their own rank.
- TAB's own commands, their completions and its console messages use the name a
  player has joined with. Only staff with TAB's permissions see them.
- To let staff see vanished players in TAB's own features, give them TAB's
  permission `tab.seevanished`.
- The extension only changes values it has set itself. Your TAB configuration
  stays as it is.

## Support

- Documentation:
  [UniversalAdmin TAB](https://universaladmin-mc.github.io/UniversalAdmin/extensions/tab/)
- Bugs and ideas:
  [issues of UniversalAdmin](https://github.com/universaladmin-mc/UniversalAdmin/issues),
  the one place for all extensions

## Building

```bash
./gradlew build   # build/libs/universaladmin-tab-<version>.jar
```

It compiles against the UniversalAdmin release named in `gradle.properties`
(from Modrinth's Maven repository) and TAB's API (from JitPack);
`-PuniversaladminJar=<path>` takes a jar you built yourself instead. The build
also checks the result against the oldest and the newest supported version of
Paper, UniversalAdmin and TAB.

For a release: raise `version` in `build.gradle.kts`, add a section to the
[changelog](CHANGELOG.md) and push the tag `v<version>`. The release workflow
publishes to GitHub and Modrinth.

## License

[GNU GPL v3.0 or later](LICENSE).
