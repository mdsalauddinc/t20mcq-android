<?php
declare(strict_types=1);

/**
 * T20MCQ Mobile API Configuration
 *
 * By default, this bridge automatically discovers and reads the Laravel .env file
 * from parent directories (../.env or ../../.env) so you don't need to duplicate
 * your MySQL credentials when uploading to cPanel (e.g., public_html/mobile-api/).
 *
 * If you host mobile-api on a separate subdomain, fill in the fallback values below.
 */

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

$env = [];
foreach ($envCandidates as $candidate) {
    if (is_file($candidate) && is_readable($candidate)) {
        $env = parseDotEnvFile($candidate);
        if (!empty($env['DB_DATABASE'])) {
            break;
        }
    }
}

return [
    'db_host'     => $env['DB_HOST']     ?? '127.0.0.1',
    'db_port'     => $env['DB_PORT']     ?? '3306',
    'db_database' => $env['DB_DATABASE'] ?? '',
    'db_username' => $env['DB_USERNAME'] ?? '',
    'db_password' => $env['DB_PASSWORD'] ?? '',
    'app_url'     => rtrim($env['APP_URL'] ?? 'https://t20mcq.com', '/'),
    'timezone'    => $env['APP_TIMEZONE'] ?? 'UTC',
    'unlock_limit'=> 2,
    'token_ttl_days' => 90,
];
