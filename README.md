# v2 dev notes:
* The JDBC SQLite driver dependency is a bit janky. Might conflict with other mods depending on how they load their
SQLite driver. 

* Fix any chat formatting issues. See the comment in the ChatTracker class.

* Periodic updates for player stats, so they get updated more often than just player disconnects. Will be nice so online
players can see their stats go up for example.


# TEAW API 2
TAPI 2 is a super simple server-side mod that updates an SQLite database with information about the ToEndAllWars Minecraft server. 
It tracks things like online players, chat history, player statistics, and more.


## Shadow Jar Note
We want to use the Grieflogger mod, which also depends on SQLite. They package their SQLite in a way
that conflicts with TAPI, so we have to shadow SQLite. If they ever fix it in a future or 26.2 version, 
have TAPI use the preferred NeoForge jar-in-jar method of relying on a library. 

## Configuration
Discord messages sent in the chat channel in the Discord are logged.
The channel is set by the Discord Integration mod's config.

## Dependencies to keep updated
* SQLite 3.54.1.0
* Discord Integration 2.0.7 (Not updated anymore, ignore)