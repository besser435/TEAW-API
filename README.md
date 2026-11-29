# v2 dev notes:
* The JDBC SQLite driver dependency is a bit janky. Might conflict with other mods depending on how they load their
SQLite driver. 

* TAPI v1 should remain as an old branch, where v2 is the new default branch. Do the same for the TEAW website.

* Normalize data. This will make querying the database harder, but will drastically cut down on the DB size.

* Fix any chat formatting issues. See the comment in the ChatTracker class.

* Periodic updates for player stats, so they get updated more often than just player disconnects. Will be nice so online
players can see their stats go up for example.

* Add Discord support to the chat tracker

# TEAW API 2
TAPI 2 is a super simple server-side mod that updates an SQLite database with information about the ToEndAllWars Minecraft server. 
It tracks things like online players, chat history, player statistics, and more.


## Shadow Jar Note
* We want to use the Grieflogger mod, which also depends on SQLite. They package their SQLite in a way
that conflicts with TAPI, so we have to shadow SQLite. If they ever fix it in a future or 26.2 version, 
have TAPI use the preferred NeoForge jar-in-jar method of relying on a library. 

## Configuration
In the `config.yml` file, there are a few options. `discord_channel_id`, & `afk_timeout`.
`discord_channel_id` is not yet implemented, as the chat logger does not log discord messages (yet).

## Dev Notes
* Be sure to keep dependencies up to date, such as sqlite-jdbc in build.gradle