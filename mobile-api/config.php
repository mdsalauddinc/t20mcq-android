<?php
declare(strict_types=1);

function parseDotEnvFile(string $path): array
{
    if (!is_file($path) || !is_readable($path)) {
        return [];
    }
    $vars = [];
    $lines = file($path, FILE_IGNORE_NEW_LINES | FILE_SKIP_EMPTY_LINES);
    if ($lines === false) {
        return [];
    }
    foreach ($lines as $line) {
        $line = trim($line);
        if ($line === '' || str_starts_with($line, '#')) {
            continue;
        }
        $eqPos = strpos($line, '=');
        if ($eqPos === false) {
            continue;
        }
        $key = trim(substr($line, 0, $eqPos));
        $val = trim(substr($line, $eqPos + 1));
        if ((str_starts_with($val, '"') && str_ends_with($val, '"')) ||
            (str_starts_with($val, "'") && str_ends_with($val, "'"))) {
            $val = substr($val, 1, -1);
        }
        $vars[$key] = $val;
    }
    return $vars;
}

$envCandidates = [
    __DIR__ . '/.env',
    dirname(__DIR__) . '/.env',
    dirname(__DIR__, 2) . '/.env',
    dirname(__DIR__, 3) . '/.env',
];

// Also check sibling folders in cPanel home directory (e.g., /home/user/t20mcq/.env)
$homeParent = dirname(__DIR__, 2);
$siblings = glob($homeParent . '/*/.env') ?: [];
foreach ($siblings as $sib) {
    $envCandidates[] = $sib;
}

$env = [];
foreach ($envCandidates as $candidate) {
    if (is_file($candidate) && is_readable($candidate)) {
        $parsed = parseDotEnvFile($candidate);
        if (!empty($parsed['DB_DATABASE'])) {
            $env = $parsed;
            break;
        }
    }
}

return [
    'db_host'        => $env['DB_HOST']     ?? '127.0.0.1',
    'db_port'        => $env['DB_PORT']     ?? '3306',
    'db_database'    => $env['DB_DATABASE'] ?? '',
    'db_username'    => $env['DB_USERNAME'] ?? '',
    'db_password'    => $env['DB_PASSWORD'] ?? '',
    'app_key'        => $env['APP_KEY']     ?? '',
    'app_url'        => rtrim($env['APP_URL'] ?? 'https://t20mcq.com', '/'),
    'timezone'       => $env['APP_TIMEZONE'] ?? 'UTC',
    'unlock_limit'   => 2,
    'token_ttl_days' => 90,
];
