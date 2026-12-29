# security

## design

- local database: sqlcipher, key generated per install with android keystore. the key is not in logs or backups.
- backups: argon2id (64 mib, 3 iterations) plus aes-256-gcm. format version 1. wrong passphrase or damaged file fails closed.
- network: only the update check and links you tap. cleartext traffic is disabled (`usesCleartextTraffic="false"` and a network security config limited to https).
- android backup is disabled for app data (`allowBackup="false"`), so the encrypted database is not copied to cloud backup.
- release apk is signed with the committed debug keystore on purpose. the keystore and its passwords are public. verify downloads with the published `.sha256` file.

## reporting

please open a private security advisory in the github repository for a vulnerability report. do not include child data, backups, passphrases or personal information in an issue, screenshot or report.

this is a parent-held record app, not a medical device or an official health record. security reports about the app are welcome; clinical questions about the content belong in the clinical review checklist.
