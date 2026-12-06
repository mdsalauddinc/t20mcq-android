<?php
declare(strict_types=1);

class MobileApiCore
{
    public PDO $pdo;
    public array $config;

    public function __construct(array $config)
    {
        $this->config = $config;
        date_default_timezone_set($config['timezone'] ?? 'UTC');

        if (empty($config['db_database']) || empty($config['db_username'])) {
            self::jsonError('Database configuration missing. Upload mobile-api inside your Laravel directory or set config.php.', 500);
        }

        $dsn = sprintf(
            'mysql:host=%s;port=%s;dbname=%s;charset=utf8mb4',
            $config['db_host'],
            $config['db_port'],
            $config['db_database']
        );

        try {
            $this->pdo = new PDO($dsn, $config['db_username'], $config['db_password'], [
                PDO::ATTR_ERRMODE => PDO::ERRMODE_EXCEPTION,
                PDO::ATTR_DEFAULT_FETCH_MODE => PDO::FETCH_ASSOC,
                PDO::ATTR_EMULATE_PREPARES => false,
            ]);
        } catch (PDOException $e) {
            self::jsonError('Database connection failed.', 500);
        }
    }

    public static function jsonResponse(mixed $data, int $status = 200): never
    {
        http_response_code($status);
        header('Content-Type: application/json; charset=utf-8');
        header('Cache-Control: no-store, no-cache, must-revalidate');
        echo json_encode($data, JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES);
        exit;
    }

    public static function jsonError(string $message, int $status = 400): never
    {
        self::jsonResponse(['ok' => false, 'message' => $message], $status);
    }

    public static function jsonInput(): array
    {
        $raw = file_get_contents('php://input');
        if ($raw === false || trim($raw) === '') {
            return $_POST ?: [];
        }
        $decoded = json_decode($raw, true);
        return is_array($decoded) ? $decoded : ($_POST ?: []);
    }

    public static function normalizePhone(?string $value): ?string
    {
        $digits = preg_replace('/\D+/', '', (string) $value);
        if ($digits === null) {
            return null;
        }
        if (str_starts_with($digits, '880')) {
            $digits = '0' . substr($digits, 3);
        }
        if (strlen($digits) === 10 && $digits[0] === '1') {
            $digits = '0' . $digits;
        }
        return preg_match('/^01[3-9]\d{8}$/', $digits) ? $digits : null;
    }

    public function findUserByLogin(string $login): ?array
    {
        $login = trim($login);
        if ($login === '') {
            return null;
        }
        if (str_contains($login, '@')) {
            $stmt = $this->pdo->prepare('SELECT * FROM users WHERE LOWER(email) = LOWER(?) LIMIT 1');
            $stmt->execute([$login]);
            $row = $stmt->fetch();
            return $row ?: null;
        }
        $phone = self::normalizePhone($login);
        if ($phone === null) {
            return null;
        }
        $stmt = $this->pdo->prepare('SELECT * FROM users WHERE email IN (?, ?, ?) LIMIT 1');
        $stmt->execute([$phone, '88' . $phone, '+88' . $phone]);
        $row = $stmt->fetch();
        return $row ?: null;
    }

    /**
     * Decrypts a Laravel encrypted cookie using APP_KEY from .env so Sign in with Google
     * via t20mcq.com/auth/redirect/google can seamlessly issue a native API Bearer token.
     */
    public function decryptLaravelCookie(string $rawCookie): ?string
    {
        $appKey = (string) ($this->config['app_key'] ?? '');
        if ($appKey === '') {
            return null;
        }
        $key = str_starts_with($appKey, 'base64:')
            ? base64_decode(substr($appKey, 7), true)
            : $appKey;
        if ($key === false || strlen($key) !== 32) {
            return null;
        }

        $json = base64_decode(urldecode($rawCookie), true);
        if ($json === false) {
            return null;
        }
        $payload = json_decode($json, true);
        if (!is_array($payload) || !isset($payload['iv'], $payload['value'], $payload['mac'])) {
            return null;
        }

        $expectedMac = hash_hmac('sha256', $payload['iv'] . $payload['value'], $key);
        if (!hash_equals($expectedMac, (string) $payload['mac'])) {
            return null;
        }

        $iv = base64_decode((string) $payload['iv'], true);
        if ($iv === false) {
            return null;
        }

        $decrypted = openssl_decrypt((string) $payload['value'], 'AES-256-CBC', $key, 0, $iv);
        if ($decrypted === false) {
            return null;
        }

        // Laravel 11 prefixes cookie values with "<hash>|"
        if (str_contains($decrypted, '|')) {
            return explode('|', $decrypted, 2)[1];
        }
        return $decrypted;
    }

    /**
     * Resolves user_id from Laravel's database sessions table or remember_web cookie.
     */
    public function resolveUserIdFromLaravelCookies(string $cookieHeader): ?int
    {
        $cookies = [];
        foreach (explode(';', $cookieHeader) as $part) {
            $kv = explode('=', trim($part), 2);
            if (count($kv) === 2) {
                $cookies[trim($kv[0])] = trim($kv[1]);
            }
        }

        // 1. Check remember_web_* cookie (contains "<userId>|<rememberToken>|<hash>")
        foreach ($cookies as $name => $val) {
            if (str_starts_with($name, 'remember_web_')) {
                $plain = $this->decryptLaravelCookie($val);
                if ($plain !== null && str_contains($plain, '|')) {
                    $parts = explode('|', $plain);
                    $uid = (int) ($parts[0] ?? 0);
                    $remToken = (string) ($parts[1] ?? '');
                    if ($uid > 0 && $remToken !== '') {
                        $stmt = $this->pdo->prepare('SELECT id FROM users WHERE id = ? AND remember_token = ? LIMIT 1');
                        $stmt->execute([$uid, $remToken]);
                        if ($stmt->fetchColumn()) {
                            return $uid;
                        }
                    }
                }
            }
        }

        // 2. Check Laravel session cookie against `sessions` table
        foreach ($cookies as $name => $val) {
            if (str_ends_with($name, '_session')) {
                $sessionId = $this->decryptLaravelCookie($val);
                if ($sessionId !== null && $sessionId !== '') {
                    $stmt = $this->pdo->prepare('SELECT user_id FROM sessions WHERE id = ? AND user_id IS NOT NULL LIMIT 1');
                    $stmt->execute([$sessionId]);
                    $uid = $stmt->fetchColumn();
                    if ($uid) {
                        return (int) $uid;
                    }
                }
            }
        }

        return null;
    }

    public function ensureTokenTable(): void
    {
        $this->pdo->exec("
            CREATE TABLE IF NOT EXISTS mobile_api_tokens (
                id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
                user_id BIGINT UNSIGNED NOT NULL,
                device_name VARCHAR(120) NULL,
                token_hash CHAR(64) NOT NULL UNIQUE,
                last_used_at DATETIME NULL,
                expires_at DATETIME NULL,
                created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
                INDEX idx_mobile_api_tokens_user (user_id)
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
        ");
    }

    public function createToken(int $userId, string $deviceName = 'Android App'): string
    {
        $this->ensureTokenTable();
        $plain = bin2hex(random_bytes(32));
        $hash = hash('sha256', $plain);
        $ttlDays = (int) ($this->config['token_ttl_days'] ?? 90);
        $expiresAt = (new DateTimeImmutable())->modify("+{$ttlDays} days")->format('Y-m-d H:i:s');

        $stmt = $this->pdo->prepare(
            'INSERT INTO mobile_api_tokens (user_id, device_name, token_hash, last_used_at, expires_at, created_at)
             VALUES (?, ?, ?, NOW(), ?, NOW())'
        );
        $stmt->execute([$userId, mb_substr($deviceName, 0, 120), $hash, $expiresAt]);
        return $plain;
    }

    public function getBearerToken(): ?string
    {
        $header = $_SERVER['HTTP_AUTHORIZATION']
            ?? $_SERVER['REDIRECT_HTTP_AUTHORIZATION']
            ?? '';

        if ($header === '' && function_exists('apache_request_headers')) {
            $headers = apache_request_headers();
            foreach ($headers as $k => $v) {
                if (strtolower($k) === 'authorization') {
                    $header = $v;
                    break;
                }
            }
        }

        if (preg_match('/Bearer\s+([A-Za-z0-9]+)/i', $header, $m)) {
            return $m[1];
        }
        return null;
    }

    public function currentUser(): ?array
    {
        $plain = $this->getBearerToken();
        if ($plain === null) {
            return null;
        }
        $this->ensureTokenTable();
        $hash = hash('sha256', $plain);
        $stmt = $this->pdo->prepare('
            SELECT u.*, t.id AS _token_id
            FROM mobile_api_tokens t
            INNER JOIN users u ON u.id = t.user_id
            WHERE t.token_hash = ?
              AND (t.expires_at IS NULL OR t.expires_at > NOW())
            LIMIT 1
        ');
        $stmt->execute([$hash]);
        $user = $stmt->fetch();
        if (!$user) {
            return null;
        }

        $upd = $this->pdo->prepare('UPDATE mobile_api_tokens SET last_used_at = NOW() WHERE id = ?');
        $upd->execute([$user['_token_id']]);

        unset($user['password'], $user['remember_token'], $user['_token_id']);
        return $user;
    }

    public function requireUser(): array
    {
        $user = $this->currentUser();
        if ($user === null) {
            self::jsonError('Unauthenticated. Please log in to continue.', 401);
        }
        if (isset($user['active']) && (int) $user['active'] === 0) {
            self::jsonError('Your account is inactive.', 403);
        }
        return $user;
    }

    public function revokeCurrentToken(): void
    {
        $plain = $this->getBearerToken();
        if ($plain === null) {
            return;
        }
        $this->ensureTokenTable();
        $stmt = $this->pdo->prepare('DELETE FROM mobile_api_tokens WHERE token_hash = ?');
        $stmt->execute([hash('sha256', $plain)]);
    }

    public function getActiveCourseIds(?array $user): array
    {
        if (!$user) {
            return [];
        }
        $userId = (int) $user['id'];
        $stmt = $this->pdo->prepare('
            SELECT DISTINCT course_id FROM course_user
            WHERE user_id = ? AND (expires_at IS NULL OR expires_at >= CURDATE())
            UNION
            SELECT DISTINCT course_id FROM orders
            WHERE user_id = ? AND status = "completed"
              AND (expires_at IS NULL OR expires_at > NOW())
        ');
        $stmt->execute([$userId, $userId]);
        return array_map('intval', $stmt->fetchAll(PDO::FETCH_COLUMN));
    }

    public function getUnlockedCategoryIds(?array $user): array
    {
        if (!$user) {
            return [];
        }
        if (($user['role'] ?? 'user') === 'admin') {
            $stmt = $this->pdo->query('SELECT id FROM categories');
            return array_map('intval', $stmt->fetchAll(PDO::FETCH_COLUMN));
        }

        $courseIds = $this->getActiveCourseIds($user);
        if (empty($courseIds)) {
            return [];
        }

        $placeholders = implode(',', array_fill(0, count($courseIds), '?'));
        $stmt = $this->pdo->prepare("SELECT DISTINCT category_id FROM category_course WHERE course_id IN ($placeholders)");
        $stmt->execute($courseIds);
        return array_map('intval', $stmt->fetchAll(PDO::FETCH_COLUMN));
    }

    public function isAdmin(?array $user): bool
    {
        return $user !== null && ($user['role'] ?? '') === 'admin';
    }

    public function unlockLimit(): int
    {
        return (int) ($this->config['unlock_limit'] ?? 2);
    }

    public function isChapterLocked(int $chapterId, ?array $user, string $flag = 'mcq'): bool
    {
        if ($this->isAdmin($user)) {
            return false;
        }
        $stmt = $this->pdo->prepare('SELECT id, subject_id FROM chapters WHERE id = ? LIMIT 1');
        $stmt->execute([$chapterId]);
        $chapter = $stmt->fetch();
        if (!$chapter) {
            return true;
        }
        $subjectId = (int) $chapter['subject_id'];
        $unlockedCats = $this->getUnlockedCategoryIds($user);
        if (!empty($unlockedCats)) {
            $stmtCats = $this->pdo->prepare("
                SELECT c.id FROM categories c
                INNER JOIN category_subject cs ON cs.category_id = c.id
                WHERE cs.subject_id = ? AND c.{$flag} = 1
            ");
            $stmtCats->execute([$subjectId]);
            $subjectCatIds = array_map('intval', $stmtCats->fetchAll(PDO::FETCH_COLUMN));
            if (!empty(array_intersect($subjectCatIds, $unlockedCats))) {
                return false;
            }
        }
        $stmtIdx = $this->pdo->prepare("SELECT id FROM chapters WHERE subject_id = ? AND {$flag} = 1 ORDER BY id ASC");
        $stmtIdx->execute([$subjectId]);
        $ids = array_map('intval', $stmtIdx->fetchAll(PDO::FETCH_COLUMN));
        $pos = array_search($chapterId, $ids, true);
        return $pos === false || $pos >= $this->unlockLimit();
    }

    public function isModelTestLocked(int $modelTestId, ?array $user): bool
    {
        if ($this->isAdmin($user)) {
            return false;
        }
        $stmt = $this->pdo->prepare('SELECT id, category_id FROM model_tests WHERE id = ? LIMIT 1');
        $stmt->execute([$modelTestId]);
        $mt = $stmt->fetch();
        if (!$mt) {
            return true;
        }
        $catId = (int) ($mt['category_id'] ?? 0);
        if ($catId > 0 && in_array($catId, $this->getUnlockedCategoryIds($user), true)) {
            return false;
        }
        $stmtAll = $this->pdo->prepare('SELECT id FROM model_tests WHERE category_id = ? ORDER BY id ASC');
        $stmtAll->execute([$catId]);
        $ids = array_map('intval', $stmtAll->fetchAll(PDO::FETCH_COLUMN));
        $pos = array_search($modelTestId, $ids, true);
        return $pos === false || $pos >= $this->unlockLimit();
    }

    public function isQuestionBankLocked(int $qbId, ?array $user): bool
    {
        if ($this->isAdmin($user)) {
            return false;
        }
        $stmt = $this->pdo->prepare('SELECT id, category_id FROM question_banks WHERE id = ? LIMIT 1');
        $stmt->execute([$qbId]);
        $qb = $stmt->fetch();
        if (!$qb) {
            return true;
        }
        $catId = (int) $qb['category_id'];
        if (in_array($catId, $this->getUnlockedCategoryIds($user), true)) {
            return false;
        }
        $stmtAll = $this->pdo->prepare('SELECT id FROM question_banks WHERE category_id = ? ORDER BY id ASC');
        $stmtAll->execute([$catId]);
        $ids = array_map('intval', $stmtAll->fetchAll(PDO::FETCH_COLUMN));
        $pos = array_search($qbId, $ids, true);
        return $pos === false || $pos >= $this->unlockLimit();
    }

    public function isLiveExamLocked(array $exam, ?array $user): bool
    {
        if ($this->isAdmin($user)) {
            return false;
        }
        $subjectId = (int) ($exam['subject_id'] ?? 0);
        if ($subjectId === 0) {
            return false;
        }
        $stmtCats = $this->pdo->prepare('SELECT category_id FROM category_subject WHERE subject_id = ?');
        $stmtCats->execute([$subjectId]);
        $catIds = array_map('intval', $stmtCats->fetchAll(PDO::FETCH_COLUMN));
        if (empty($catIds)) {
            return false;
        }
        $unlockedCats = $this->getUnlockedCategoryIds($user);
        foreach ($catIds as $catId) {
            if (in_array($catId, $unlockedCats, true)) {
                return false;
            }
            $stmtSubs = $this->pdo->prepare('
                SELECT s.id FROM subjects s
                INNER JOIN category_subject cs ON cs.subject_id = s.id
                WHERE cs.category_id = ? AND s.live_exam = 1
                ORDER BY s.id ASC
            ');
            $stmtSubs->execute([$catId]);
            $subIds = array_map('intval', $stmtSubs->fetchAll(PDO::FETCH_COLUMN));
            $pos = array_search($subjectId, $subIds, true);
            if ($pos !== false && $pos < $this->unlockLimit()) {
                return false;
            }
        }
        return true;
    }

    public function absoluteAssetUrl(?string $path): ?string
    {
        if ($path === null || trim($path) === '') {
            return null;
        }
        if (preg_match('/^https?:\/\//i', $path)) {
            return $path;
        }
        return $this->config['app_url'] . '/' . ltrim($path, '/');
    }

    public function formatUser(array $user): array
    {
        return [
            'id' => (int) $user['id'],
            'name' => $user['name'],
            'email' => $user['email'],
            'avatar' => $this->absoluteAssetUrl($user['avatar'] ?? null),
            'role' => $user['role'] ?? 'user',
            'referral_code' => $user['referral_code'] ?? null,
            'active_courses' => $this->getUserActiveCoursesList((int) $user['id']),
            'unlocked_category_ids' => $this->getUnlockedCategoryIds($user),
        ];
    }

    public function getUserActiveCoursesList(int $userId): array
    {
        $stmt = $this->pdo->prepare('
            SELECT c.id, c.title, c.subtitle, c.slug, c.thumbnail, cu.purchased_at, cu.expires_at
            FROM course_user cu
            INNER JOIN courses c ON c.id = cu.course_id
            WHERE cu.user_id = ? AND (cu.expires_at IS NULL OR cu.expires_at >= CURDATE())
            ORDER BY cu.expires_at DESC
        ');
        $stmt->execute([$userId]);
        $rows = $stmt->fetchAll();
        foreach ($rows as &$r) {
            $r['id'] = (int) $r['id'];
            $r['thumbnail'] = $this->absoluteAssetUrl($r['thumbnail'] ?? null);
        }
        return $rows;
    }
}
