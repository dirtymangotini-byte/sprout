# privacy

baby book is free and private by default.

- no account, no sign-in, no ads, no subscription, no analytics and no crash reporting.
- child records, carers, logs, measurements, notes, allergies and birth details stay on the phone in an encrypted local database (sqlcipher). the database key is generated on the device and held by the android keystore.
- the only permission is internet. it is used by the optional update check and when you tap a link to an official page. no child data, record or device id is sent with the update check.
- the update check is on by default and can be switched off in settings. when on, it asks github for the latest release of this repository at most once a day.
- pdf and csv exports are not encrypted. they are written only where you choose through the android file picker.
- full backups are encrypted with a key derived from your passphrase (argon2id) and aes-256-gcm. the passphrase is not stored and cannot be recovered. anyone with the file and passphrase can read it, so keep both safe.
- deleting a child removes the child and their records from this phone. the app keeps soft-deleted rows in the encrypted database so backups and later sync can respect the deletion.
- the app does not request storage, location, contacts, camera or microphone permissions. there is no cloud server run by this project.
- github is the only third party involved, for downloads, the update check and links you choose to open. see github’s privacy statement for how github handles web requests.
