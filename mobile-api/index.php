<?php
declare(strict_types=1);

header('Access-Control-Allow-Origin: *');
header('Access-Control-Allow-Headers: Authorization, Content-Type, Accept');
header('Access-Control-Allow-Methods: GET, POST, PUT, DELETE, OPTIONS');

if (($_SERVER['REQUEST_METHOD'] ?? 'GET') === 'OPTIONS') {
    http_response_code(204);
    exit;
}

require_once __DIR__ . '/core.php';

$config = require __DIR__ . '/config.php';
$api = new MobileApiCore($config);

$method = strtoupper($_SERVER['REQUEST_METHOD'] ?? 'GET');
$requestUri = parse_url($_SERVER['REQUEST_URI'] ?? '/', PHP_URL_PATH) ?: '/';
$scriptDir = rtrim(str_replace('\\', '/', dirname($_SERVER['SCRIPT_NAME'] ?? '')), '/');
$path = $requestUri;
if ($scriptDir !== '' && $scriptDir !== '/' && str_starts_with($path, $scriptDir)) {
    $path = substr($path, strlen($scriptDir));
}
if (str_starts_with($path, '/index.php')) {
    $path = substr($path, strlen('/index.php'));
}
$path = '/' . trim($path, '/');
if (str_starts_with($path, '/v1/')) {
    $path = substr($path, 3);
} elseif ($path === '/v1') {
    $path = '/';
}

try {
    if ($method === 'GET' && ($path === '/' || $path === '/health')) {
        MobileApiCore::jsonResponse([
            'ok' => true,
            'service' => 'T20MCQ Mobile API',
            'version' => '3.2.0',
            'server_time' => date('c'),
        ]);
    }

    // =========================================================================
    // AUTH: EMAIL / PHONE LOGIN, REGISTER, GOOGLE SESSION EXCHANGE, LOGOUT, ME
    // =========================================================================
    if ($method === 'POST' && $path === '/auth/login') {
        $input = MobileApiCore::jsonInput();
        $login = trim((string) ($input['identifier'] ?? $input['email'] ?? ''));
        $password = (string) ($input['password'] ?? '');
        $deviceName = trim((string) ($input['device_name'] ?? 'Android App'));

        if ($login === '' || $password === '') {
            MobileApiCore::jsonError('Please enter your email/mobile number and password.', 422);
        }

        $user = $api->findUserByLogin($login);
        if (!$user || !password_verify($password, (string) $user['password'])) {
            MobileApiCore::jsonError('Invalid email/mobile number or password.', 401);
        }
        if (isset($user['active']) && (int) $user['active'] === 0) {
            MobileApiCore::jsonError('Your account has been deactivated.', 403);
        }

        $token = $api->createToken((int) $user['id'], $deviceName);
        unset($user['password'], $user['remember_token']);

        MobileApiCore::jsonResponse(['ok' => true, 'token' => $token, 'user' => $api->formatUser($user)]);
    }

    if ($method === 'POST' && $path === '/auth/register') {
        $input = MobileApiCore::jsonInput();
        $name = trim((string) ($input['name'] ?? ''));
        $identifier = trim((string) ($input['identifier'] ?? $input['email'] ?? ''));
        $password = (string) ($input['password'] ?? '');
        $passwordConfirmation = (string) ($input['password_confirmation'] ?? $password);
        $referralCode = trim((string) ($input['referral'] ?? ''));
        $deviceName = trim((string) ($input['device_name'] ?? 'Android App'));

        if ($name === '' || mb_strlen($name) > 255) {
            MobileApiCore::jsonError('Please enter your full name.', 422);
        }
        if ($identifier === '') {
            MobileApiCore::jsonError('Enter your email address or mobile number.', 422);
        }
        if (strlen($password) < 8) {
            MobileApiCore::jsonError('Password must be at least 8 characters.', 422);
        }
        if ($password !== $passwordConfirmation) {
            MobileApiCore::jsonError('Password confirmation does not match.', 422);
        }

        $isEmail = str_contains($identifier, '@');
        if ($isEmail) {
            $normalized = strtolower($identifier);
            if (!filter_var($normalized, FILTER_VALIDATE_EMAIL)) {
                MobileApiCore::jsonError('Enter a valid email address.', 422);
            }
        } else {
            $normalized = MobileApiCore::normalizePhone($identifier);
            if ($normalized === null) {
                MobileApiCore::jsonError('Enter a valid email or mobile number, e.g. 01712345678.', 422);
            }
        }

        if ($api->findUserByLogin($normalized) !== null) {
            MobileApiCore::jsonError('This email address or mobile number is already registered.', 422);
        }

        $referralUserId = null;
        if ($referralCode !== '') {
            $stmtRef = $api->pdo->prepare('SELECT id FROM users WHERE referral_code = ? LIMIT 1');
            $stmtRef->execute([$referralCode]);
            $refId = $stmtRef->fetchColumn();
            if ($refId) {
                $referralUserId = (int) $refId;
            }
        }

        $hash = password_hash($password, PASSWORD_BCRYPT);
        $stmtIns = $api->pdo->prepare('
            INSERT INTO users (name, email, password, role, active, referral_user_id, created_at, updated_at)
            VALUES (?, ?, ?, "user", 1, ?, NOW(), NOW())
        ');
        $stmtIns->execute([$name, $normalized, $hash, $referralUserId]);
        $userId = (int) $api->pdo->lastInsertId();

        $stmtUser = $api->pdo->prepare('SELECT * FROM users WHERE id = ? LIMIT 1');
        $stmtUser->execute([$userId]);
        $user = $stmtUser->fetch();
        $token = $api->createToken($userId, $deviceName);
        unset($user['password'], $user['remember_token']);

        MobileApiCore::jsonResponse(['ok' => true, 'token' => $token, 'user' => $api->formatUser($user)], 201);
    }

    /**
     * Bridges t20mcq.com's existing Sign in with Google / Facebook Laravel session
     * straight into a native Android Bearer token without modifying bdrosan/t20mcq_new!
     */
    if ($method === 'POST' && $path === '/auth/google-session') {
        $input = MobileApiCore::jsonInput();
        $cookieHeader = (string) ($input['cookies'] ?? ($_SERVER['HTTP_COOKIE'] ?? ''));
        $deviceName = trim((string) ($input['device_name'] ?? 'Android Google Login'));

        $userId = $api->resolveUserIdFromLaravelCookies($cookieHeader);
        if ($userId === null) {
            MobileApiCore::jsonError('Google sign-in session not found. Please try again.', 401);
        }

        $stmt = $api->pdo->prepare('SELECT * FROM users WHERE id = ? LIMIT 1');
        $stmt->execute([$userId]);
        $user = $stmt->fetch();
        if (!$user) {
            MobileApiCore::jsonError('User account not found.', 404);
        }

        $token = $api->createToken($userId, $deviceName);
        unset($user['password'], $user['remember_token']);
        MobileApiCore::jsonResponse(['ok' => true, 'token' => $token, 'user' => $api->formatUser($user)]);
    }

    if ($method === 'POST' && $path === '/auth/logout') {
        $api->revokeCurrentToken();
        MobileApiCore::jsonResponse(['ok' => true, 'message' => 'Logged out.']);
    }

    if ($method === 'GET' && $path === '/auth/me') {
        $user = $api->requireUser();
        MobileApiCore::jsonResponse(['ok' => true, 'user' => $api->formatUser($user)]);
    }

    // =========================================================================
    // HOME & TOP SCORERS
    // =========================================================================
    if ($method === 'GET' && $path === '/home') {
        $user = $api->currentUser();
        $today = date('Y-m-d');

        $counts = [
            'questions' => (int) $api->pdo->query('SELECT COUNT(*) FROM mcq_questions')->fetchColumn(),
            'notes' => (int) $api->pdo->query('SELECT COUNT(*) FROM notes')->fetchColumn(),
            'model_tests' => (int) $api->pdo->query('SELECT COUNT(*) FROM model_tests')->fetchColumn(),
            'live_exams' => (int) $api->pdo->query('SELECT COUNT(*) FROM live_exams')->fetchColumn(),
            'question_banks' => (int) $api->pdo->query('SELECT COUNT(*) FROM question_banks')->fetchColumn(),
        ];

        $stmtExams = $api->pdo->prepare('
            SELECT le.*, s.name AS subject_name, s.slug AS subject_slug,
                   (SELECT COUNT(*) FROM live_exam_questions q WHERE q.live_exam_id = le.id) AS questions_count
            FROM live_exams le
            INNER JOIN subjects s ON s.id = le.subject_id
            WHERE le.live_at = ?
            ORDER BY le.id ASC
        ');
        $stmtExams->execute([$today]);
        $todayLiveExams = $stmtExams->fetchAll();

        $attemptedIds = [];
        if ($user) {
            $stmtAtt = $api->pdo->prepare('SELECT live_exam_id FROM live_exam_user_attempts WHERE user_id = ?');
            $stmtAtt->execute([(int) $user['id']]);
            $attemptedIds = array_map('intval', $stmtAtt->fetchAll(PDO::FETCH_COLUMN));
        }

        foreach ($todayLiveExams as &$exam) {
            $exam['id'] = (int) $exam['id'];
            $exam['subject_id'] = (int) $exam['subject_id'];
            $exam['marks'] = (int) $exam['marks'];
            $exam['passing_marks'] = (int) $exam['passing_marks'];
            $exam['negative_marks'] = (int) ($exam['negative_marks'] ?? 0);
            $exam['duration'] = (int) $exam['duration'];
            $exam['questions_count'] = (int) $exam['questions_count'];
            $exam['is_locked'] = $api->isLiveExamLocked($exam, $user);
            $exam['has_attempted'] = in_array($exam['id'], $attemptedIds, true);
            $exam['is_html'] = !empty($exam['html_content']);
            unset($exam['html_content'], $exam['answer_key']);
        }
        unset($exam);

        MobileApiCore::jsonResponse([
            'ok' => true,
            'counts' => $counts,
            'today_live_exams' => $todayLiveExams,
            'top_scorers' => [
                'daily' => fetchTopScorers($api, 'daily', 3, 0),
                'weekly' => fetchTopScorers($api, 'weekly', 3, 0),
                'monthly' => fetchTopScorers($api, 'monthly', 3, 0),
            ],
            'user' => $user ? $api->formatUser($user) : null,
        ]);
    }

    if ($method === 'GET' && $path === '/top-scorers') {
        $period = (string) ($_GET['period'] ?? 'daily');
        if (!in_array($period, ['daily', 'weekly', 'monthly', 'last_month'], true)) {
            $period = 'daily';
        }
        $page = max(1, (int) ($_GET['page'] ?? 1));
        $perPage = min(50, max(5, (int) ($_GET['per_page'] ?? 30)));
        $offset = ($page - 1) * $perPage;
        MobileApiCore::jsonResponse([
            'ok' => true,
            'period' => $period,
            'page' => $page,
            'data' => fetchTopScorers($api, $period, $perPage, $offset),
        ]);
    }

    // =========================================================================
    // AUTOMATIC BACKGROUND OFFLINE SYNC ENDPOINTS
    // =========================================================================
    if ($method === 'GET' && $path === '/sync/catalog') {
        $user = $api->currentUser();
        $unlockedCats = $api->getUnlockedCategoryIds($user);
        $isAdmin = $api->isAdmin($user);
        $limit = $api->unlockLimit();

        $categories = $api->pdo->query('SELECT id, name, slug, image, description, mcq, model_test, live_exam, question_bank, video, notes, parent_id FROM categories WHERE active = 1 ORDER BY id ASC')->fetchAll();
        foreach ($categories as &$c) {
            $c['id'] = (int) $c['id'];
            $c['parent_id'] = $c['parent_id'] !== null ? (int) $c['parent_id'] : null;
            $c['mcq'] = (bool) $c['mcq'];
            $c['model_test'] = (bool) $c['model_test'];
            $c['live_exam'] = (bool) $c['live_exam'];
            $c['question_bank'] = (bool) $c['question_bank'];
            $c['video'] = (bool) $c['video'];
            $c['notes'] = (bool) $c['notes'];
            $c['image'] = $api->absoluteAssetUrl($c['image'] ?? null);
        }
        unset($c);

        $subjects = $api->pdo->query('SELECT id, name, slug, image, description, mcq, model_test, live_exam, question_bank, video, notes, parent_id FROM subjects WHERE active = 1 ORDER BY id ASC')->fetchAll();
        foreach ($subjects as &$s) {
            $s['id'] = (int) $s['id'];
            $s['parent_id'] = $s['parent_id'] !== null ? (int) $s['parent_id'] : null;
            $s['mcq'] = (bool) $s['mcq'];
            $s['model_test'] = (bool) $s['model_test'];
            $s['live_exam'] = (bool) $s['live_exam'];
            $s['question_bank'] = (bool) $s['question_bank'];
            $s['video'] = (bool) $s['video'];
            $s['notes'] = (bool) $s['notes'];
            $s['image'] = $api->absoluteAssetUrl($s['image'] ?? null);
        }
        unset($s);

        $catSubPivot = $api->pdo->query('SELECT category_id, subject_id FROM category_subject')->fetchAll();
        $subjectCatMap = [];
        foreach ($catSubPivot as &$p) {
            $p['category_id'] = (int) $p['category_id'];
            $p['subject_id'] = (int) $p['subject_id'];
            $subjectCatMap[$p['subject_id']][] = $p['category_id'];
        }
        unset($p);

        $chapters = $api->pdo->query('
            SELECT ch.id, ch.name, ch.slug, ch.description, ch.mcq, ch.notes, ch.subject_id,
                   (SELECT COUNT(*) FROM mcq_questions mq WHERE mq.chapter_id = ch.id) AS mcq_count,
                   (SELECT COUNT(*) FROM notes n WHERE n.chapter_id = ch.id) AS notes_count
            FROM chapters ch
            ORDER BY ch.subject_id ASC, ch.id ASC
        ')->fetchAll();

        $mcqIdxBySub = [];
        $notesIdxBySub = [];
        foreach ($chapters as &$ch) {
            $ch['id'] = (int) $ch['id'];
            $ch['subject_id'] = (int) $ch['subject_id'];
            $ch['mcq'] = (bool) $ch['mcq'];
            $ch['notes'] = (bool) $ch['notes'];
            $ch['mcq_count'] = (int) $ch['mcq_count'];
            $ch['notes_count'] = (int) $ch['notes_count'];

            $sid = $ch['subject_id'];
            $mIdx = $ch['mcq'] ? ($mcqIdxBySub[$sid] ?? 0) : $limit;
            if ($ch['mcq']) $mcqIdxBySub[$sid] = $mIdx + 1;
            $nIdx = $ch['notes'] ? ($notesIdxBySub[$sid] ?? 0) : $limit;
            if ($ch['notes']) $notesIdxBySub[$sid] = $nIdx + 1;

            $subCats = $subjectCatMap[$sid] ?? [];
            $hasPurchased = $isAdmin || !empty(array_intersect($subCats, $unlockedCats));
            $freeUnlocked = ($ch['mcq'] && $mIdx < $limit) || ($ch['notes'] && $nIdx < $limit);
            $ch['is_locked'] = !$hasPurchased && !$freeUnlocked;
        }
        unset($ch);

        $modelTests = $api->pdo->query('
            SELECT mt.id, mt.name, mt.slug, mt.description, mt.marks, mt.duration, mt.category_id,
                   (SELECT COUNT(*) FROM model_test_questions q WHERE q.model_test_id = mt.id) AS question_count
            FROM model_tests mt
            ORDER BY mt.category_id ASC, mt.id ASC
        ')->fetchAll();

        $mtIdxByCat = [];
        foreach ($modelTests as &$mt) {
            $mt['id'] = (int) $mt['id'];
            $mt['category_id'] = $mt['category_id'] !== null ? (int) $mt['category_id'] : 0;
            $mt['marks'] = (int) $mt['marks'];
            $mt['duration'] = (int) $mt['duration'];
            $mt['question_count'] = (int) $mt['question_count'];
            $cid = $mt['category_id'];
            $idx = $mtIdxByCat[$cid] ?? 0;
            $mtIdxByCat[$cid] = $idx + 1;
            $mt['is_locked'] = !($isAdmin || in_array($cid, $unlockedCats, true)) && $idx >= $limit;
        }
        unset($mt);

        $questionBanks = $api->pdo->query('
            SELECT qb.id, qb.name, qb.slug, qb.description, qb.category_id,
                   (SELECT COUNT(*) FROM question_bank_questions q WHERE q.question_bank_id = qb.id) AS question_count
            FROM question_banks qb
            ORDER BY qb.category_id ASC, qb.id ASC
        ')->fetchAll();

        $qbIdxByCat = [];
        foreach ($questionBanks as &$qb) {
            $qb['id'] = (int) $qb['id'];
            $qb['category_id'] = (int) $qb['category_id'];
            $qb['question_count'] = (int) $qb['question_count'];
            $cid = $qb['category_id'];
            $idx = $qbIdxByCat[$cid] ?? 0;
            $qbIdxByCat[$cid] = $idx + 1;
            $qb['is_locked'] = !($isAdmin || in_array($cid, $unlockedCats, true)) && $idx >= $limit;
        }
        unset($qb);

        MobileApiCore::jsonResponse([
            'ok' => true,
            'synced_at' => date('c'),
            'unlocked_category_ids' => $unlockedCats,
            'categories' => $categories,
            'subjects' => $subjects,
            'category_subject' => $catSubPivot,
            'chapters' => $chapters,
            'model_tests' => $modelTests,
            'question_banks' => $questionBanks,
        ]);
    }

    if ($method === 'GET' && preg_match('#^/sync/chapter/(\d+)$#', $path, $m)) {
        $user = $api->currentUser();
        $chapterId = (int) $m[1];
        $mcqLocked = $api->isChapterLocked($chapterId, $user, 'mcq');
        $notesLocked = $api->isChapterLocked($chapterId, $user, 'notes');
        if ($mcqLocked && $notesLocked) {
            MobileApiCore::jsonError('This chapter is locked. Purchase a course to unlock it.', 403);
        }
        $mcqs = [];
        if (!$mcqLocked) {
            $stmt = $api->pdo->prepare('SELECT id, chapter_id, question, answer1, answer2, answer3, answer4, correct_answer, explanation, title, html FROM mcq_questions WHERE chapter_id = ? ORDER BY id ASC');
            $stmt->execute([$chapterId]);
            $mcqs = formatQuestionRows($stmt->fetchAll());
        }
        $notes = [];
        if (!$notesLocked) {
            $stmt = $api->pdo->prepare('SELECT id, chapter_id, title, html, updated_at FROM notes WHERE chapter_id = ? ORDER BY id ASC');
            $stmt->execute([$chapterId]);
            $notes = $stmt->fetchAll();
            foreach ($notes as &$n) {
                $n['id'] = (int) $n['id'];
                $n['chapter_id'] = (int) $n['chapter_id'];
            }
            unset($n);
        }
        MobileApiCore::jsonResponse(['ok' => true, 'chapter_id' => $chapterId, 'mcqs' => $mcqs, 'notes' => $notes]);
    }

    if ($method === 'GET' && preg_match('#^/sync/model-test/(\d+)$#', $path, $m)) {
        $user = $api->currentUser();
        $mtId = (int) $m[1];
        if ($api->isModelTestLocked($mtId, $user)) {
            MobileApiCore::jsonError('Locked model test.', 403);
        }
        $stmt = $api->pdo->prepare('SELECT id, model_test_id, question, answer1, answer2, answer3, answer4, correct_answer, explanation, title, html FROM model_test_questions WHERE model_test_id = ? ORDER BY id ASC');
        $stmt->execute([$mtId]);
        MobileApiCore::jsonResponse(['ok' => true, 'model_test_id' => $mtId, 'questions' => formatQuestionRows($stmt->fetchAll())]);
    }

    if ($method === 'GET' && preg_match('#^/sync/question-bank/(\d+)$#', $path, $m)) {
        $user = $api->currentUser();
        $qbId = (int) $m[1];
        if ($api->isQuestionBankLocked($qbId, $user)) {
            MobileApiCore::jsonError('Locked question bank.', 403);
        }
        $stmt = $api->pdo->prepare('SELECT id, question_bank_id, question, answer1, answer2, answer3, answer4, correct_answer, explanation, title, html FROM question_bank_questions WHERE question_bank_id = ? ORDER BY id ASC');
        $stmt->execute([$qbId]);
        MobileApiCore::jsonResponse(['ok' => true, 'question_bank_id' => $qbId, 'questions' => formatQuestionRows($stmt->fetchAll())]);
    }

    if ($method === 'GET' && ($path === '/sync/blogs' || $path === '/blogs')) {
        $stmt = $api->pdo->query('SELECT id, title, slug, body, image, created_at FROM blogs ORDER BY id DESC LIMIT 50');
        $blogs = $stmt->fetchAll();
        foreach ($blogs as &$b) {
            $b['id'] = (int) $b['id'];
            $b['image'] = $api->absoluteAssetUrl($b['image'] ?? null);
        }
        unset($b);
        MobileApiCore::jsonResponse(['ok' => true, 'data' => $blogs]);
    }

    if ($method === 'GET' && $path === '/corrections') {
        $rows = [];
        try {
            $stmt = $api->pdo->query('
                SELECT cp.id, cp.title, cp.body, cp.created_at, le.topic AS exam_topic
                FROM correction_posts cp
                LEFT JOIN live_exams le ON le.id = cp.live_exam_id
                ORDER BY cp.id DESC LIMIT 50
            ');
            $rows = $stmt->fetchAll();
            foreach ($rows as &$r) {
                $r['id'] = (int) $r['id'];
            }
            unset($r);
        } catch (Throwable $e) {
            $rows = [];
        }
        MobileApiCore::jsonResponse(['ok' => true, 'data' => $rows]);
    }

    if ($method === 'GET' && $path === '/videos') {
        $stmt = $api->pdo->query('SELECT v.id, v.title, v.slug, v.thumbnail, v.video_url, v.description, v.subject_id, s.name AS subject_name FROM videos v INNER JOIN subjects s ON s.id = v.subject_id ORDER BY v.id DESC LIMIT 100');
        $videos = $stmt->fetchAll();
        foreach ($videos as &$v) {
            $v['id'] = (int) $v['id'];
            $v['subject_id'] = (int) $v['subject_id'];
            $v['thumbnail'] = $api->absoluteAssetUrl($v['thumbnail'] ?? null);
        }
        unset($v);
        MobileApiCore::jsonResponse(['ok' => true, 'data' => $videos]);
    }

    if ($method === 'GET' && $path === '/courses') {
        $user = $api->currentUser();
        $activeIds = $api->getActiveCourseIds($user);
        $stmt = $api->pdo->query('SELECT id, title, subtitle, slug, thumbnail, cover_image, feature1, feature2, feature3, classes, sheets, exams, price, sale_price, validity FROM courses WHERE is_active = 1 ORDER BY id DESC');
        $courses = $stmt->fetchAll();
        foreach ($courses as &$c) {
            $c['id'] = (int) $c['id'];
            $c['price'] = (float) $c['price'];
            $c['sale_price'] = $c['sale_price'] !== null ? (float) $c['sale_price'] : null;
            $c['validity'] = (int) $c['validity'];
            $c['thumbnail'] = $api->absoluteAssetUrl($c['thumbnail'] ?? null);
            $c['cover_image'] = $api->absoluteAssetUrl($c['cover_image'] ?? null);
            $c['is_enrolled'] = in_array($c['id'], $activeIds, true);
            $c['purchase_url'] = $api->config['app_url'] . '/user/purchase-course/' . $c['slug'];
        }
        unset($c);
        MobileApiCore::jsonResponse(['ok' => true, 'data' => $courses]);
    }

    // =========================================================================
    // LIVE EXAMS OFFLINE SYNC (ROUTINE, ARCHIVE, SYLLABUS, FAVOURITES, MERIT)
    // =========================================================================
    if ($method === 'GET' && $path === '/sync/live-exams-catalog') {
        $user = $api->currentUser();
        $today = date('Y-m-d');
        $unlockedCats = $api->getUnlockedCategoryIds($user);
        $isAdmin = $api->isAdmin($user);
        $limit = $api->unlockLimit();

        $stmtCats = $api->pdo->prepare('
            SELECT c.id, c.name, c.slug, c.parent_id
            FROM categories c
            WHERE c.live_exam = 1 AND c.active = 1
            ORDER BY c.id ASC
        ');
        $stmtCats->execute();
        $cats = $stmtCats->fetchAll();

        $subjectsOut = [];
        $seenSubjectIds = [];
        foreach ($cats as $cat) {
            $catId = (int) $cat['id'];
            $hasPurchased = $isAdmin || in_array($catId, $unlockedCats, true);
            $stmtSubs = $api->pdo->prepare('
                SELECT s.id, s.name, s.slug,
                       (SELECT COUNT(*) FROM live_exams le WHERE le.subject_id = s.id AND le.live_at = ?) AS today_exam_count,
                       (SELECT sy.syllabus FROM syllabi sy WHERE sy.subject_id = s.id LIMIT 1) AS syllabus
                FROM subjects s
                INNER JOIN category_subject cs ON cs.subject_id = s.id
                WHERE cs.category_id = ? AND s.live_exam = 1
                ORDER BY s.id ASC
            ');
            $stmtSubs->execute([$today, $catId]);
            foreach ($stmtSubs->fetchAll() as $idx => $s) {
                $sid = (int) $s['id'];
                if (isset($seenSubjectIds[$sid])) continue;
                $seenSubjectIds[$sid] = true;
                $subjectsOut[] = [
                    'id' => $sid,
                    'category_id' => $catId,
                    'name' => $s['name'],
                    'slug' => $s['slug'],
                    'today_exam_count' => (int) $s['today_exam_count'],
                    'is_locked' => !$hasPurchased && $idx >= $limit,
                    'syllabus' => $s['syllabus'] ?: null,
                ];
            }
        }

        $attemptsByExam = [];
        $favQuestionIds = [];
        if ($user) {
            $stmtAtt = $api->pdo->prepare('SELECT live_exam_id, score, correct_answers, wrong_answers, skipped_questions FROM live_exam_user_attempts WHERE user_id = ?');
            $stmtAtt->execute([(int) $user['id']]);
            foreach ($stmtAtt->fetchAll() as $a) {
                $attemptsByExam[(int) $a['live_exam_id']] = $a;
            }
            $stmtFav = $api->pdo->prepare('SELECT live_exam_question_id FROM live_exam_favourites WHERE user_id = ?');
            $stmtFav->execute([(int) $user['id']]);
            $favQuestionIds = array_map('intval', $stmtFav->fetchAll(PDO::FETCH_COLUMN));
        }

        $stmtExams = $api->pdo->query('
            SELECT le.id, le.subject_id, le.topic, le.slug, le.description, le.marks, le.passing_marks,
                   le.negative_marks, le.duration, le.live_at,
                   (le.html_content IS NOT NULL AND le.html_content != "") AS is_html,
                   (SELECT COUNT(*) FROM live_exam_questions q WHERE q.live_exam_id = le.id) AS questions_count
            FROM live_exams le
            ORDER BY le.live_at DESC, le.id DESC
            LIMIT 500
        ');
        $examsOut = [];
        foreach ($stmtExams->fetchAll() as $e) {
            $eid = (int) $e['id'];
            $att = $attemptsByExam[$eid] ?? null;
            $bucket = $e['live_at'] === $today ? 'TODAY' : ($e['live_at'] > $today ? 'UPCOMING' : 'ARCHIVE');
            $examsOut[] = [
                'id' => $eid,
                'subject_id' => (int) $e['subject_id'],
                'topic' => $e['topic'],
                'slug' => $e['slug'],
                'description' => $e['description'],
                'marks' => (int) $e['marks'],
                'passing_marks' => (int) $e['passing_marks'],
                'negative_marks' => (int) ($e['negative_marks'] ?? 0),
                'duration' => (int) $e['duration'],
                'live_at' => $e['live_at'],
                'bucket' => $bucket,
                'questions_count' => (int) $e['questions_count'],
                'is_locked' => $api->isLiveExamLocked($e, $user),
                'has_attempted' => $att !== null,
                'attempt_score' => $att !== null ? (float) $att['score'] : null,
                'attempt_correct' => $att !== null ? (int) $att['correct_answers'] : null,
                'attempt_wrong' => $att !== null ? (int) $att['wrong_answers'] : null,
                'attempt_skipped' => $att !== null ? (int) $att['skipped_questions'] : null,
                'is_html' => (bool) $e['is_html'],
            ];
        }

        MobileApiCore::jsonResponse([
            'ok' => true,
            'today' => $today,
            'subjects' => $subjectsOut,
            'exams' => $examsOut,
            'favourite_question_ids' => $favQuestionIds,
        ]);
    }

    if ($method === 'GET' && preg_match('#^/sync/live-exam-archive/(\d+)$#', $path, $m)) {
        $user = $api->currentUser();
        $examId = (int) $m[1];
        $today = date('Y-m-d');

        $stmt = $api->pdo->prepare('SELECT * FROM live_exams WHERE id = ? LIMIT 1');
        $stmt->execute([$examId]);
        $exam = $stmt->fetch();
        if (!$exam) {
            MobileApiCore::jsonError('Exam not found.', 404);
        }
        if ($exam['live_at'] >= $today) {
            MobileApiCore::jsonError('Archive data is only published after the live exam day.', 403);
        }
        if ($api->isLiveExamLocked($exam, $user)) {
            MobileApiCore::jsonError('This archived exam is locked. Enroll in a course to unlock it.', 403);
        }

        $stmtQ = $api->pdo->prepare('SELECT id, live_exam_id, question, answer1, answer2, answer3, answer4, correct_answer, explanation, title, html FROM live_exam_questions WHERE live_exam_id = ? ORDER BY id ASC');
        $stmtQ->execute([$examId]);
        $questions = formatQuestionRows($stmtQ->fetchAll());
        foreach ($questions as &$q) {
            $q['live_exam_id'] = (int) $q['live_exam_id'];
        }
        unset($q);

        $userAnswers = [];
        if ($user) {
            $stmtAtt = $api->pdo->prepare('SELECT id FROM live_exam_user_attempts WHERE user_id = ? AND live_exam_id = ? LIMIT 1');
            $stmtAtt->execute([(int) $user['id'], $examId]);
            $attId = $stmtAtt->fetchColumn();
            if ($attId) {
                $stmtUa = $api->pdo->prepare('SELECT live_exam_question_id, answer FROM live_exam_answers WHERE live_exam_user_attempt_id = ?');
                $stmtUa->execute([(int) $attId]);
                foreach ($stmtUa->fetchAll() as $row) {
                    $userAnswers[(string) $row['live_exam_question_id']] = (string) $row['answer'];
                }
            }
        }

        $stmtList = $api->pdo->prepare('
            SELECT a.user_id, u.name, a.score, a.correct_answers, a.wrong_answers, a.time_taken
            FROM live_exam_user_attempts a
            INNER JOIN users u ON u.id = a.user_id
            WHERE a.live_exam_id = ?
            ORDER BY a.score DESC, a.is_omr DESC, (a.time_taken IS NULL) ASC, a.time_taken ASC
            LIMIT 50
        ');
        $stmtList->execute([$examId]);
        $meritList = [];
        foreach ($stmtList->fetchAll() as $idx => $r) {
            $meritList[] = [
                'rank' => $idx + 1,
                'user_id' => (int) $r['user_id'],
                'name' => $r['name'],
                'score' => (float) $r['score'],
                'correct_answers' => (int) $r['correct_answers'],
                'wrong_answers' => (int) $r['wrong_answers'],
                'time_taken' => $r['time_taken'] !== null ? (int) $r['time_taken'] : null,
                'is_me' => $user !== null && (int) $r['user_id'] === (int) $user['id'],
            ];
        }

        MobileApiCore::jsonResponse([
            'ok' => true,
            'live_exam_id' => $examId,
            'subject_id' => (int) $exam['subject_id'],
            'questions' => $questions,
            'user_answers' => $userAnswers,
            'merit_list' => $meritList,
        ]);
    }

    // =========================================================================
    // LIVE EXAMS (ONLINE ONLY)
    // =========================================================================
    if ($method === 'GET' && $path === '/live-exams/categories') {
        $today = date('Y-m-d');
        $stmt = $api->pdo->prepare('
            SELECT c.id, c.name, c.slug, c.parent_id,
                   (SELECT COUNT(DISTINCT le.id)
                    FROM live_exams le
                    INNER JOIN category_subject cs ON cs.subject_id = le.subject_id
                    WHERE cs.category_id = c.id AND le.live_at = ?) AS today_exam_count
            FROM categories c
            WHERE c.live_exam = 1 AND c.active = 1
            ORDER BY c.id ASC
        ');
        $stmt->execute([$today]);
        $cats = $stmt->fetchAll();
        foreach ($cats as &$c) {
            $c['id'] = (int) $c['id'];
            $c['parent_id'] = $c['parent_id'] !== null ? (int) $c['parent_id'] : null;
            $c['today_exam_count'] = (int) $c['today_exam_count'];
        }
        unset($c);
        MobileApiCore::jsonResponse(['ok' => true, 'data' => $cats]);
    }

    if ($method === 'GET' && preg_match('#^/live-exams/subjects/(\d+)$#', $path, $m)) {
        $user = $api->currentUser();
        $categoryId = (int) $m[1];
        $today = date('Y-m-d');
        $stmt = $api->pdo->prepare('
            SELECT s.id, s.name, s.slug,
                   (SELECT COUNT(*) FROM live_exams le WHERE le.subject_id = s.id AND le.live_at = ?) AS today_exam_count
            FROM subjects s
            INNER JOIN category_subject cs ON cs.subject_id = s.id
            WHERE cs.category_id = ? AND s.live_exam = 1
            ORDER BY s.id ASC
        ');
        $stmt->execute([$today, $categoryId]);
        $subjects = $stmt->fetchAll();
        $hasPurchased = $api->isAdmin($user) || in_array($categoryId, $api->getUnlockedCategoryIds($user), true);
        $limit = $api->unlockLimit();
        foreach ($subjects as $idx => &$s) {
            $s['id'] = (int) $s['id'];
            $s['today_exam_count'] = (int) $s['today_exam_count'];
            $s['is_locked'] = !$hasPurchased && $idx >= $limit;
        }
        unset($s);
        MobileApiCore::jsonResponse(['ok' => true, 'data' => $subjects]);
    }

    if ($method === 'GET' && preg_match('#^/live-exams/list/(\d+)$#', $path, $m)) {
        $user = $api->currentUser();
        $subjectId = (int) $m[1];
        $today = date('Y-m-d');

        $stmtExams = $api->pdo->prepare('
            SELECT le.*,
                   (SELECT COUNT(*) FROM live_exam_questions q WHERE q.live_exam_id = le.id) AS questions_count,
                   (SELECT COUNT(*) FROM live_exam_user_attempts a WHERE a.live_exam_id = le.id) AS attendee_count
            FROM live_exams le
            WHERE le.subject_id = ?
            ORDER BY le.live_at DESC, le.id DESC LIMIT 100
        ');
        $stmtExams->execute([$subjectId]);
        $all = $stmtExams->fetchAll();

        $attemptsByExam = [];
        if ($user) {
            $stmtAtt = $api->pdo->prepare('SELECT live_exam_id, score FROM live_exam_user_attempts WHERE user_id = ?');
            $stmtAtt->execute([(int) $user['id']]);
            foreach ($stmtAtt->fetchAll() as $a) {
                $attemptsByExam[(int) $a['live_exam_id']] = (float) $a['score'];
            }
        }

        $todayList = [];
        $upcomingList = [];
        $archiveList = [];
        foreach ($all as $exam) {
            $eid = (int) $exam['id'];
            $item = [
                'id' => $eid,
                'topic' => $exam['topic'],
                'slug' => $exam['slug'],
                'description' => $exam['description'],
                'marks' => (int) $exam['marks'],
                'passing_marks' => (int) $exam['passing_marks'],
                'negative_marks' => (int) ($exam['negative_marks'] ?? 0),
                'duration' => (int) $exam['duration'],
                'live_at' => $exam['live_at'],
                'subject_id' => $subjectId,
                'questions_count' => (int) $exam['questions_count'],
                'attendee_count' => (int) $exam['attendee_count'],
                'is_locked' => $api->isLiveExamLocked($exam, $user),
                'has_attempted' => array_key_exists($eid, $attemptsByExam),
                'attempt_score' => $attemptsByExam[$eid] ?? null,
                'is_html' => !empty($exam['html_content']),
            ];
            if ($exam['live_at'] === $today) $todayList[] = $item;
            elseif ($exam['live_at'] > $today) $upcomingList[] = $item;
            else $archiveList[] = $item;
        }
        usort($upcomingList, fn($a, $b) => strcmp($a['live_at'], $b['live_at']));

        $stmtSyl = $api->pdo->prepare('SELECT syllabus FROM syllabi WHERE subject_id = ? LIMIT 1');
        $stmtSyl->execute([$subjectId]);
        $syllabus = $stmtSyl->fetchColumn() ?: null;

        MobileApiCore::jsonResponse([
            'ok' => true,
            'syllabus' => $syllabus,
            'today' => $todayList,
            'upcoming' => array_slice($upcomingList, 0, 20),
            'archive' => array_slice($archiveList, 0, 50),
        ]);
    }

    if ($method === 'POST' && preg_match('#^/live-exams/([^/]+)/start$#', $path, $m)) {
        $user = $api->requireUser();
        $slug = urldecode($m[1]);
        $stmt = $api->pdo->prepare('SELECT * FROM live_exams WHERE slug = ? LIMIT 1');
        $stmt->execute([$slug]);
        $exam = $stmt->fetch();
        if (!$exam) MobileApiCore::jsonError('Live exam not found.', 404);
        if ($api->isLiveExamLocked($exam, $user)) MobileApiCore::jsonError('This exam is locked. Purchase a course to unlock it.', 403);

        $examId = (int) $exam['id'];
        $userId = (int) $user['id'];
        $stmtAtt = $api->pdo->prepare('SELECT id FROM live_exam_user_attempts WHERE user_id = ? AND live_exam_id = ? LIMIT 1');
        $stmtAtt->execute([$userId, $examId]);
        if ($stmtAtt->fetch()) MobileApiCore::jsonError('You have already attempted this exam.', 409);

        $stmtStart = $api->pdo->prepare('SELECT * FROM live_exam_starts WHERE live_exam_id = ? AND user_id = ? LIMIT 1');
        $stmtStart->execute([$examId, $userId]);
        $start = $stmtStart->fetch();
        if ($start && ($start['mode'] ?? null) === 'omr') {
            MobileApiCore::jsonError('You started this exam as an OMR exam.', 409);
        }
        if (!$start) {
            $stmtIns = $api->pdo->prepare('INSERT INTO live_exam_starts (live_exam_id, user_id, started_at, created_at, updated_at) VALUES (?, ?, NOW(), NOW(), NOW())');
            $stmtIns->execute([$examId, $userId]);
            $elapsed = 0;
        } else {
            $elapsed = max(0, time() - (strtotime((string) $start['started_at']) ?: time()));
        }

        $isHtml = !empty($exam['html_content']);
        $questions = [];
        if (!$isHtml) {
            $stmtQ = $api->pdo->prepare('SELECT id, question, answer1, answer2, answer3, answer4, title, html FROM live_exam_questions WHERE live_exam_id = ? ORDER BY id ASC');
            $stmtQ->execute([$examId]);
            foreach ($stmtQ->fetchAll() as $q) {
                $q['id'] = (int) $q['id'];
                $questions[] = $q;
            }
        }
        MobileApiCore::jsonResponse([
            'ok' => true,
            'live_exam' => [
                'id' => $examId,
                'topic' => $exam['topic'],
                'slug' => $exam['slug'],
                'marks' => (int) $exam['marks'],
                'passing_marks' => (int) $exam['passing_marks'],
                'negative_marks' => (int) ($exam['negative_marks'] ?? 0),
                'duration' => (int) $exam['duration'],
                'live_at' => $exam['live_at'],
                'is_html' => $isHtml,
            ],
            'questions' => $questions,
            'html' => $isHtml ? $exam['html_content'] : null,
            'elapsed' => $elapsed,
        ]);
    }

    if ($method === 'POST' && $path === '/live-exams/submit') {
        $user = $api->requireUser();
        $input = MobileApiCore::jsonInput();
        $examId = (int) ($input['live_exam_id'] ?? 0);
        $answers = is_array($input['answers'] ?? null) ? $input['answers'] : [];

        $stmt = $api->pdo->prepare('SELECT * FROM live_exams WHERE id = ? LIMIT 1');
        $stmt->execute([$examId]);
        $exam = $stmt->fetch();
        if (!$exam) MobileApiCore::jsonError('Live exam not found.', 404);

        $userId = (int) $user['id'];
        $stmtAtt = $api->pdo->prepare('SELECT id FROM live_exam_user_attempts WHERE user_id = ? AND live_exam_id = ? LIMIT 1');
        $stmtAtt->execute([$userId, $examId]);
        if ($stmtAtt->fetch()) MobileApiCore::jsonError('Already submitted.', 409);

        $stmtQ = $api->pdo->prepare('SELECT id, correct_answer FROM live_exam_questions WHERE live_exam_id = ?');
        $stmtQ->execute([$examId]);
        $questions = $stmtQ->fetchAll();
        $totalQuestions = count($questions);
        $correctMap = [];
        foreach ($questions as $q) $correctMap[(int) $q['id']] = (string) $q['correct_answer'];

        $correct = 0;
        $wrong = 0;
        $validAnswers = [];
        foreach ($answers as $qid => $ans) {
            $qidInt = (int) $qid;
            $ansStr = (string) $ans;
            if (!isset($correctMap[$qidInt]) || !in_array($ansStr, ['1', '2', '3', '4'], true)) continue;
            $validAnswers[$qidInt] = $ansStr;
            if ($correctMap[$qidInt] === $ansStr) $correct++;
            else $wrong++;
        }

        $score = round($correct - ($wrong * ((float) ($exam['negative_marks'] ?? 0)) / 100.0), 2);
        $skipped = max(0, $totalQuestions - count($validAnswers));

        $stmtStart = $api->pdo->prepare('SELECT started_at FROM live_exam_starts WHERE user_id = ? AND live_exam_id = ? LIMIT 1');
        $stmtStart->execute([$userId, $examId]);
        $startedAt = $stmtStart->fetchColumn();
        $maxSec = ((int) $exam['duration']) * 60;
        $timeTaken = $startedAt ? min(max(0, time() - (strtotime((string) $startedAt) ?: time())), $maxSec) : min(max(0, (int) ($input['time_taken'] ?? 0)), $maxSec);

        $api->pdo->beginTransaction();
        try {
            $stmtIns = $api->pdo->prepare('
                INSERT INTO live_exam_user_attempts
                (live_exam_id, user_id, score, total_questions, correct_answers, wrong_answers, skipped_questions, time_taken, status, is_omr, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, "completed", 0, NOW(), NOW())
            ');
            $stmtIns->execute([$examId, $userId, $score, $totalQuestions, $correct, $wrong, $skipped, $timeTaken]);
            $attemptId = (int) $api->pdo->lastInsertId();

            $stmtAns = $api->pdo->prepare('INSERT INTO live_exam_answers (live_exam_question_id, live_exam_user_attempt_id, answer, created_at, updated_at) VALUES (?, ?, ?, NOW(), NOW())');
            foreach ($validAnswers as $qidInt => $ansStr) $stmtAns->execute([$qidInt, $attemptId, $ansStr]);
            $api->pdo->commit();
        } catch (Throwable $e) {
            $api->pdo->rollBack();
            MobileApiCore::jsonError('Failed to save submission.', 500);
        }

        $tomorrow = date('l, F jS', strtotime('+1 day'));
        MobileApiCore::jsonResponse([
            'ok' => true,
            'message' => "Live exam submitted! Result & merit list will publish tomorrow, {$tomorrow}.",
            'attempt_id' => $attemptId,
        ]);
    }

    if ($method === 'GET' && preg_match('#^/live-exams/([^/]+)/result$#', $path, $m)) {
        $user = $api->requireUser();
        $slug = urldecode($m[1]);
        $today = date('Y-m-d');
        $stmt = $api->pdo->prepare('SELECT * FROM live_exams WHERE slug = ? LIMIT 1');
        $stmt->execute([$slug]);
        $exam = $stmt->fetch();
        if (!$exam) MobileApiCore::jsonError('Live exam not found.', 404);

        $examId = (int) $exam['id'];
        $userId = (int) $user['id'];
        $published = $exam['live_at'] < $today;

        $stmtAtt = $api->pdo->prepare('SELECT * FROM live_exam_user_attempts WHERE user_id = ? AND live_exam_id = ? LIMIT 1');
        $stmtAtt->execute([$userId, $examId]);
        $attempt = $stmtAtt->fetch() ?: null;

        $questions = [];
        $userAnswers = [];
        if ($published) {
            $stmtQ = $api->pdo->prepare('SELECT id, question, answer1, answer2, answer3, answer4, correct_answer, explanation, title, html FROM live_exam_questions WHERE live_exam_id = ? ORDER BY id ASC');
            $stmtQ->execute([$examId]);
            $questions = formatQuestionRows($stmtQ->fetchAll());
            if ($attempt) {
                $stmtUa = $api->pdo->prepare('SELECT live_exam_question_id, answer FROM live_exam_answers WHERE live_exam_user_attempt_id = ?');
                $stmtUa->execute([(int) $attempt['id']]);
                foreach ($stmtUa->fetchAll() as $row) $userAnswers[(string) $row['live_exam_question_id']] = (string) $row['answer'];
            }
        }
        MobileApiCore::jsonResponse([
            'ok' => true,
            'published' => $published,
            'live_exam' => ['id' => $examId, 'topic' => $exam['topic'], 'slug' => $exam['slug'], 'marks' => (int) $exam['marks'], 'passing_marks' => (int) $exam['passing_marks'], 'negative_marks' => (int) ($exam['negative_marks'] ?? 0), 'duration' => (int) $exam['duration'], 'live_at' => $exam['live_at']],
            'attempt' => $attempt ? ['id' => (int) $attempt['id'], 'score' => (float) $attempt['score'], 'total_questions' => (int) $attempt['total_questions'], 'correct_answers' => (int) $attempt['correct_answers'], 'wrong_answers' => (int) $attempt['wrong_answers'], 'skipped_questions' => (int) $attempt['skipped_questions'], 'time_taken' => $attempt['time_taken'] !== null ? (int) $attempt['time_taken'] : null] : null,
            'questions' => $questions,
            'user_answers' => $userAnswers,
        ]);
    }

    if ($method === 'GET' && preg_match('#^/live-exams/([^/]+)/merit-list$#', $path, $m)) {
        $user = $api->currentUser();
        $slug = urldecode($m[1]);
        $today = date('Y-m-d');
        $stmt = $api->pdo->prepare('SELECT id, topic, slug, live_at, marks, passing_marks FROM live_exams WHERE slug = ? LIMIT 1');
        $stmt->execute([$slug]);
        $exam = $stmt->fetch();
        if (!$exam) MobileApiCore::jsonError('Live exam not found.', 404);
        if ($exam['live_at'] >= $today) {
            MobileApiCore::jsonResponse(['ok' => true, 'published' => false, 'merit_list' => [], 'my_rank' => null]);
        }
        $stmtList = $api->pdo->prepare('
            SELECT a.user_id, u.name, a.score, a.correct_answers, a.wrong_answers, a.time_taken
            FROM live_exam_user_attempts a
            INNER JOIN users u ON u.id = a.user_id
            WHERE a.live_exam_id = ?
            ORDER BY a.score DESC, a.is_omr DESC, (a.time_taken IS NULL) ASC, a.time_taken ASC
            LIMIT 100
        ');
        $stmtList->execute([(int) $exam['id']]);
        $meritList = [];
        $myRank = null;
        foreach ($stmtList->fetchAll() as $idx => $r) {
            $rank = $idx + 1;
            if ($user && (int) $r['user_id'] === (int) $user['id']) $myRank = $rank;
            $meritList[] = ['rank' => $rank, 'user_id' => (int) $r['user_id'], 'name' => $r['name'], 'score' => (float) $r['score'], 'correct_answers' => (int) $r['correct_answers'], 'wrong_answers' => (int) $r['wrong_answers'], 'time_taken' => $r['time_taken'] !== null ? (int) $r['time_taken'] : null];
        }
        MobileApiCore::jsonResponse(['ok' => true, 'published' => true, 'merit_list' => $meritList, 'my_rank' => $myRank]);
    }

    if ($method === 'GET' && $path === '/user/dashboard') {
        $user = $api->requireUser();
        $userId = (int) $user['id'];
        $stmtPerf = $api->pdo->prepare('
            SELECT COUNT(*) AS total_exams,
                   COALESCE(AVG(CASE WHEN total_questions > 0 THEN (score / total_questions) * 100 ELSE 0 END), 0) AS average_score,
                   COALESCE(MAX(CASE WHEN total_questions > 0 THEN (score / total_questions) * 100 ELSE 0 END), 0) AS highest_score
            FROM live_exam_user_attempts WHERE user_id = ?
        ');
        $stmtPerf->execute([$userId]);
        $perf = $stmtPerf->fetch();
        $stmtRecent = $api->pdo->prepare('
            SELECT a.id, a.live_exam_id, le.topic, le.slug, le.live_at, s.name AS subject_name,
                   a.score, a.total_questions, a.correct_answers, a.wrong_answers, a.skipped_questions, a.time_taken
            FROM live_exam_user_attempts a
            INNER JOIN live_exams le ON le.id = a.live_exam_id
            INNER JOIN subjects s ON s.id = le.subject_id
            WHERE a.user_id = ? ORDER BY a.created_at DESC LIMIT 30
        ');
        $stmtRecent->execute([$userId]);
        $recent = $stmtRecent->fetchAll();
        foreach ($recent as &$r) {
            $r['id'] = (int) $r['id'];
            $r['live_exam_id'] = (int) $r['live_exam_id'];
            $r['score'] = (float) $r['score'];
            $r['total_questions'] = (int) $r['total_questions'];
            $r['correct_answers'] = (int) $r['correct_answers'];
            $r['wrong_answers'] = (int) $r['wrong_answers'];
            $r['skipped_questions'] = (int) $r['skipped_questions'];
            $r['time_taken'] = $r['time_taken'] !== null ? (int) $r['time_taken'] : null;
        }
        unset($r);
        MobileApiCore::jsonResponse([
            'ok' => true,
            'user' => $api->formatUser($user),
            'performance' => [
                'total_exams' => (int) ($perf['total_exams'] ?? 0),
                'average_score' => round((float) ($perf['average_score'] ?? 0), 2),
                'highest_score' => round((float) ($perf['highest_score'] ?? 0), 2),
                'favourites_count' => 0,
            ],
            'recent_exams' => $recent,
        ]);
    }

    MobileApiCore::jsonError("Endpoint not found: {$method} {$path}", 404);
} catch (Throwable $e) {
    MobileApiCore::jsonError('Internal server error.', 500);
}

function formatQuestionRows(array $rows): array
{
    foreach ($rows as &$r) {
        $r['id'] = (int) $r['id'];
        if (isset($r['chapter_id'])) $r['chapter_id'] = (int) $r['chapter_id'];
        if (isset($r['model_test_id'])) $r['model_test_id'] = (int) $r['model_test_id'];
        if (isset($r['question_bank_id'])) $r['question_bank_id'] = (int) $r['question_bank_id'];
        $r['correct_answer'] = $r['correct_answer'] !== null ? (string) $r['correct_answer'] : null;
    }
    return $rows;
}

function fetchTopScorers(MobileApiCore $api, string $period, int $limit, int $offset): array
{
    $now = new DateTimeImmutable();
    [$start, $end] = match ($period) {
        'weekly' => [$now->modify('monday this week')->format('Y-m-d 00:00:00'), $now->modify('sunday this week')->format('Y-m-d 23:59:59')],
        'monthly' => [$now->format('Y-m-01 00:00:00'), $now->format('Y-m-t 23:59:59')],
        'last_month' => [$now->modify('first day of last month')->format('Y-m-d 00:00:00'), $now->modify('last day of last month')->format('Y-m-d 23:59:59')],
        default => [$now->modify('-1 day')->format('Y-m-d 00:00:00'), $now->modify('-1 day')->format('Y-m-d 23:59:59')],
    };
    $stmt = $api->pdo->prepare('
        SELECT a.user_id, u.name, u.avatar, ROUND(SUM(a.score), 2) AS total_score, COUNT(*) AS exams_attempted
        FROM live_exam_user_attempts a
        INNER JOIN users u ON u.id = a.user_id
        WHERE a.created_at BETWEEN ? AND ? AND (u.is_dummy IS NULL OR u.is_dummy = 0)
        GROUP BY a.user_id, u.name, u.avatar
        ORDER BY total_score DESC, (MIN(a.time_taken) IS NULL) ASC, MIN(a.time_taken) ASC
        LIMIT ? OFFSET ?
    ');
    $stmt->bindValue(1, $start);
    $stmt->bindValue(2, $end);
    $stmt->bindValue(3, $limit, PDO::PARAM_INT);
    $stmt->bindValue(4, $offset, PDO::PARAM_INT);
    $stmt->execute();
    $res = [];
    foreach ($stmt->fetchAll() as $idx => $r) {
        $res[] = [
            'rank' => $offset + $idx + 1,
            'user_id' => (int) $r['user_id'],
            'name' => $r['name'],
            'avatar' => $api->absoluteAssetUrl($r['avatar'] ?? null),
            'total_score' => (float) $r['total_score'],
            'exams_attempted' => (int) $r['exams_attempted'],
        ];
    }
    return $res;
}
