# T20MCQ Mobile API Bridge (cPanel Drop-In)

This standalone PHP 8.2+ folder connects the **T20MCQ Android App** directly to your existing **t20mcq.com** MySQL database—with **zero modifications** to `bdrosan/t20mcq_new`.

## 1-Minute cPanel Deployment
1. Zip the `mobile-api` folder and upload it into your `t20mcq.com` public web root on cPanel (`public_html/mobile-api/`).
2. Extract it so `https://t20mcq.com/mobile-api/index.php` exists.
3. **Zero password editing needed:** `config.php` automatically reads `DB_HOST`, `DB_DATABASE`, `DB_USERNAME`, and `DB_PASSWORD` from Laravel's `.env` file in the parent directory (`../.env`).
4. **Zero manual SQL needed:** On the first login/register, `mobile_api_tokens` is created automatically.
5. Open `https://t20mcq.com/mobile-api/health` in your browser—you should see:
   ```json
   {"ok":true,"service":"T20MCQ Mobile API","version":"1.0.0"}
   ```

## Security Notes
- Never commit real credentials into `config.php`—rely on auto-reading Laravel's `.env` on cPanel.
- Tokens are stored as SHA-256 hashes in `mobile_api_tokens` and expire after 90 days.
- Passwords are verified and created with PHP `PASSWORD_BCRYPT`, 100% compatible with Laravel's `Hash::make()`.
