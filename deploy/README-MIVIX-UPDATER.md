# MIVIX APK publishing and VPS updater

## GitHub build/release flow

- GitHub Actions runs the existing Java tests and builds a signed release APK.
- Release tags are allocated sequentially as `mivix-v1`, `mivix-v2`, etc.
- The APK and its `latest.json` are published as assets of a public GitHub Release.
- The old direct SSH deployment from GitHub Actions is intentionally removed. The VPS is the only publisher of `latest.apk` and `latest.json`.

The signing keystore and existing signing secrets are unchanged.

## VPS setup

Expected web directory: `/var/www/proba/updates/mivix`.

Install requirements and copy the updater files:

```bash
sudo apt-get update
sudo apt-get install -y curl jq
sudo curl -fsSL https://raw.githubusercontent.com/michmail/ant-calculator/main/deploy/mivix-update-check.sh -o /usr/local/sbin/mivix-update-check
sudo chmod 0755 /usr/local/sbin/mivix-update-check
sudo curl -fsSL https://raw.githubusercontent.com/michmail/ant-calculator/main/deploy/mivix-update-check.service -o /etc/systemd/system/mivix-update-check.service
sudo curl -fsSL https://raw.githubusercontent.com/michmail/ant-calculator/main/deploy/mivix-update-check.timer -o /etc/systemd/system/mivix-update-check.timer
sudo mkdir -p /var/www/proba/updates/mivix
```

### One-time reset for the new version sequence

The previous server metadata has versionCode 77. Since the owner will manually install the new version 1, reset only the server's comparison baseline once, before enabling the timer:

```bash
sudo cp -a /var/www/proba/updates/mivix/latest.json /var/www/proba/updates/mivix/latest.json.before-v1 2>/dev/null || true
printf '%s\n' '{"versionCode":0,"versionName":"0","apk":"","sha256":"","description":"Version sequence reset"}' | sudo tee /var/www/proba/updates/mivix/latest.json >/dev/null
```

This does not delete the currently served APK. The first successful poll sees GitHub version 1 as newer, downloads it, verifies SHA-256, then switches `latest.apk` and `latest.json`.

### Enable and run

```bash
sudo systemctl daemon-reload
sudo systemctl enable --now mivix-update-check.timer
sudo systemctl start mivix-update-check.service
sudo systemctl status mivix-update-check.service --no-pager
sudo systemctl list-timers mivix-update-check.timer
```

Logs:

```bash
sudo journalctl -u mivix-update-check.service -n 100 --no-pager
```

The timer checks at boot and then every 24 hours. If the GitHub version is not newer, it does not replace anything. A failed download or checksum check leaves the current served APK untouched.

## Important

The GitHub repository is public, so the VPS can read its Releases without a token. The APK remains signed using the existing GitHub Actions keystore secrets. The Android in-app update checker is a separate follow-up task and is not changed here.
