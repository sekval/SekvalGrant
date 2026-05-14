SekvalGrant 1.2.1

Что добавлено:
1) Хранилище токенов/настроек/статистики:
   - config.yml -> storage.type: YAML | SQL
   - config.yml -> storage.key: UUID | NAME
   - при SQL используется простой JDBC (SQLite работает сразу, MySQL/MariaDB требует JDBC-драйвер на сервере)

2) /gant toggle
   - включает/выключает получение подарков
   - если OFF: игрок не показывается в GUI выбора игрока
   - если OFF: /grant <игрок> <группа> выдаст сообщение target-toggle-off

3) PlaceholderAPI (%sg_*%):
   - %sg_tokens_me_<group>%
   - %sg_tokens_<name>_<group>%
   - %sg_toggle_me%
   - %sg_toggle_<name>%
   - %sg_grant_size_me%
   - %sg_grant_size_<name>%
   - %sg_grant_size_me_<group>%
   - %sg_grant_size_<name>_<group>%

4) GUI: gui.yml (рядом с config.yml)
   - редактируются slot/material/name/lore
   - поддержка material: basehead-<base64>

Сборка:
  mvn -DskipTests package
  jar будет в target/
