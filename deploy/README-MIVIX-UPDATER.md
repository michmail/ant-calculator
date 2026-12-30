# VI-MIX APK publishing and VPS updater

## GitHub build and release

- GitHub Actions runs the Java tests and builds a signed Android APK.
- Release tags are allocated sequentially as `mivix-v1`, `mivix-v2`, etc.
- The public app version is `1.0.N`; Android `versionCode` is a separate monotonically increasing number.
- Each GitHub Release contains the APK and `latest.json` with its SHA-256 checksum.
- The VPS validates the release tag against the public version name, verifies the APK checksum, then atomically updates `latest.apk` and `latest.json`.

## VPS installation

Expected web directory: `/var/www/proba/updates/mivix`.

Install requirements and updater files:

```bash
sudo apt-get update
sudo apt-get install -y curl jq
sudo curl -fsSL https://raw.githubusercontent.com/michmail/ant-calculator/main/deploy/mivix-update-check.sh -o /usr/local/sbin/mivix-update-check
sudo chmod 0755 /usr/local/sbin/mivix-update-check
sudo curl -fsSL https://raw.githubusercontent.com/michmail/ant-calculator/main/deploy/mivix-update-check.service -o /etc/systemd/system/mivix-update-check.service
sudo curl -fsSL https://raw.githubusercontent.com/michmail/ant-calculator/main/deploy/mivix-update-check.timer -o /etc/systemd/system/mivix-update-check.timer
sudo mkdir -p /var/www/proba/updates/mivix
sudo systemctl daemon-reload
sudo systemctl enable --now mivix-update-check.timer
sudo systemctl start mivix-update-check.service
```

The timer runs two minutes after boot and then every 10 minutes. A failed download or checksum check leaves the currently served APK and metadata unchanged.

Check status and logs:

```bash
sudo systemctl cat mivix-update-check.timer
sudo systemctl list-timers mivix-update-check.timer
sudo journalctl -u mivix-update-check.service -n 100 --no-pager
```

## Android in-app updater

The app silently checks the HTTPS update endpoint at launch, at most once every six hours. If a newer version is available, it asks before downloading and handing the APK to Android's package installer. The APK SHA-256 is checked against `latest.json` before installation. Android also enforces the existing app-signing certificate during package installation.

The manual **Проверить обновления** action remains available in app settings.
