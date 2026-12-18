# Серверная проверка банов по устройству (без паролей)

Клиент передаёт анонимный SHA-256 хеш устройства (`device_hash`) при событиях `login` и `register` (без IMEI, MAC, телефона, IP, почты и паролей).
Чтобы бан невозможно было обойти с телефона, добавьте таблицу и проверку на сервере (`mostchat_server.hpp`):

## SQLite таблицы
```sql
CREATE TABLE IF NOT EXISTS user_devices (
  username TEXT PRIMARY KEY,
  device_hash TEXT NOT NULL,
  updated_at INTEGER
);

CREATE TABLE IF NOT EXISTS banned_devices (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  username TEXT UNIQUE,
  device_hash TEXT,
  reason TEXT,
  created_at INTEGER
);
```

## События Socket.IO
1. При `login` / `register`:
   - Проверьте, есть ли `username` или `device_hash` в `banned_devices`.
   - Если найден — отправьте `auth_banned` с `{ "msg": "Доступ заблокирован", "reason": reason }` и не впускайте пользователя.
   - Иначе сохраните пару `(username, device_hash)` в `user_devices`.
2. `admin_ban_user` (`{ admin_uid, username, reason }`):
   - Проверьте на сервере, что `admin_uid` принадлежит администратору (`adm_67`).
   - Найдите `device_hash` в `user_devices` по `username` и добавьте запись в `banned_devices`.
   - Отправьте `account_banned` всем активным сокетам этого пользователя/устройства и разошлите обновлённый список `ban_list_updated` администратору.
3. `admin_unban_user` (`{ admin_uid, username }`):
   - Удалите запись из `banned_devices` и отправьте `ban_list_updated`.
4. `admin_get_bans` (`{ admin_uid }`):
   - Верните список `banned_devices` событием `ban_list_updated`.
