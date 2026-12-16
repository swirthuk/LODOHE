# ============================================================
#  Запуск учебного приложения «Библиотека им. Ф. М. Достоевского»
#
#  Скрипт сам:
#    1. проверяет Java и MySQL;
#    2. при первом запуске спрашивает пароль MySQL и сохраняет его;
#    3. собирает WAR через Maven;
#    4. разворачивает WAR в Tomcat 10.1;
#    5. запускает Tomcat и открывает браузер.
#
#  Если Tomcat лежит в другом месте, задайте переменную:
#    $env:TOMCAT_HOME = "D:\tomcat"
# ============================================================

$ErrorActionPreference = "Stop"
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8
$OutputEncoding = [System.Text.Encoding]::UTF8

$root = $PSScriptRoot
$url = "http://localhost:8080/dostoevsky-library/"
$warName = "dostoevsky-library.war"
$warPath = Join-Path $root "target\$warName"
$propsPath = Join-Path $root "src\main\resources\application.properties"

function Write-Step($number, $text) {
    Write-Host "[$number/5] $text" -ForegroundColor Cyan
}

function Fail($text) {
    Write-Host ""
    Write-Host "[ОШИБКА] $text" -ForegroundColor Red
    exit 1
}

Write-Host ""
Write-Host "============================================================" -ForegroundColor DarkYellow
Write-Host "  Библиотека им. Ф. М. Достоевского" -ForegroundColor Yellow
Write-Host "  Запуск веб-приложения" -ForegroundColor Yellow
Write-Host "============================================================" -ForegroundColor DarkYellow
Write-Host ""

Set-Location $root

# ---------- 1. Java и MySQL ----------

if (-not $env:JAVA_HOME) {
    $jdk = "C:\Program Files\Eclipse Adoptium\jdk-25.0.4.101-hotspot"
    if (Test-Path (Join-Path $jdk "bin\java.exe")) {
        $env:JAVA_HOME = $jdk
    }
}

if (-not (Get-Command java -ErrorAction SilentlyContinue)) {
    Fail "Java не найдена. Установите JDK 25 или добавьте его в PATH."
}
Write-Step 1 "Java найдена."

$mysqlService = Get-Service -Name "MySQL" -ErrorAction SilentlyContinue

if ($null -ne $mysqlService) {
    if ($mysqlService.Status -ne "Running") {
        Write-Host "      Запускаю службу MySQL..."
        try {
            Start-Service -Name "MySQL" -ErrorAction Stop
        } catch {
            Fail "Не удалось запустить MySQL. Запустите скрипт от имени администратора или запустите службу вручную."
        }
    }
    Write-Host "      MySQL работает."
} else {
    Write-Host "      Служба MySQL не найдена — пропускаю проверку."
}

# ---------- 2. Пароль MySQL ----------

$props = [System.IO.File]::ReadAllText($propsPath)
$passwordArg = if ($args.Count -ge 1) { [string]$args[0] } else { $null }

if ($props -match "db\.password=CHANGE_ME") {
    $password = $passwordArg

    if ([string]::IsNullOrWhiteSpace($password)) {
        Write-Host ""
        Write-Host "[2/5] Пароль MySQL ещё не указан."
        Write-Host "      Он сохранится в src\main\resources\application.properties."
        Write-Host "      Для локального MySQL из этого проекта обычно: 1234"
        $password = Read-Host "Пароль MySQL"
    }

    if ([string]::IsNullOrWhiteSpace($password)) {
        Fail "Пароль не введён."
    }

    $props = $props.Replace("db.password=CHANGE_ME", "db.password=$password")
    [System.IO.File]::WriteAllText($propsPath, $props, (New-Object System.Text.UTF8Encoding($false)))
    Write-Host "      Пароль сохранён."
} else {
    Write-Host "      Пароль MySQL уже настроен."
}

Write-Step 2 "Пароль MySQL настроен."

# ---------- 3. Сборка ----------

if (-not (Get-Command mvn -ErrorAction SilentlyContinue)) {
    Fail "Maven не найден в PATH. Установите Maven или добавьте его в PATH."
}

Write-Step 3 "Сборка проекта через Maven..."

& mvn -q clean package -DskipTests
if ($LASTEXITCODE -ne 0) {
    Fail "Сборка завершилась с ошибкой. Запустите «mvn clean package» вручную, чтобы увидеть подробности."
}

if (-not (Test-Path $warPath)) {
    Fail "Файл target\$warName не появился после сборки."
}
Write-Host "      WAR собран: target\$warName"

# ---------- 4. Tomcat ----------

$candidates = @()
if ($env:TOMCAT_HOME) { $candidates += $env:TOMCAT_HOME }
$candidates += "C:\Users\user\AppData\Local\Temp\opencode\tomcat\apache-tomcat-10.1.63"
$candidates += "C:\Program Files\Apache Software Foundation\Tomcat 10.1"

$tomcat = $null
foreach ($candidate in $candidates) {
    if ($candidate -and (Test-Path (Join-Path $candidate "bin\startup.bat"))) {
        $tomcat = $candidate
        break
    }
}

if (-not $tomcat) {
    Fail "Tomcat 10.1 не найден. Задайте переменную TOMCAT_HOME, например: `$env:TOMCAT_HOME = 'D:\tomcat'"
}

Write-Step 4 "Развёртывание в Tomcat..."
Write-Host "      $tomcat"

# Явно задаём каталог Tomcat для catalina.bat: так скрипт работает,
# даже если в системе осталась неверная переменная CATALINA_HOME.
$env:CATALINA_HOME = $tomcat
$env:CATALINA_BASE = $tomcat

$listening = $false
try {
    $connection = Get-NetTCPConnection -LocalPort 8080 -State Listen -ErrorAction Stop
    $listening = $null -ne $connection
} catch {
    $listening = $false
}

if ($listening) {
    Write-Host "      Tomcat уже запущен — перезапускаю для чистой сборки..."
    & (Join-Path $tomcat "bin\shutdown.bat") | Out-Null

    for ($attempt = 1; $attempt -le 20; $attempt++) {
        Start-Sleep -Milliseconds 500
        $stillListening = Get-NetTCPConnection -LocalPort 8080 -State Listen -ErrorAction SilentlyContinue
        if (-not $stillListening) {
            break
        }
    }

    $stillListening = Get-NetTCPConnection -LocalPort 8080 -State Listen -ErrorAction SilentlyContinue
    if ($stillListening) {
        $ownerPid = ($stillListening | Select-Object -First 1).OwningProcess
        $owner = Get-Process -Id $ownerPid -ErrorAction SilentlyContinue
        if ($owner -and $owner.ProcessName -eq "java") {
            Stop-Process -Id $ownerPid -Force -ErrorAction SilentlyContinue
            Start-Sleep -Seconds 2
        }
    }

    if (Get-NetTCPConnection -LocalPort 8080 -State Listen -ErrorAction SilentlyContinue) {
        Fail "Порт 8080 занят другим процессом. Остановите его и повторите запуск."
    }
}

# Удаляем старую распакованную версию, чтобы Tomcat развернул свежий WAR.
$explodedPath = Join-Path $tomcat "webapps\dostoevsky-library"
if (Test-Path $explodedPath) {
    Remove-Item -Path $explodedPath -Recurse -Force
}
$workPath = Join-Path $tomcat "work\Catalina\localhost\dostoevsky-library"
if (Test-Path $workPath) {
    Remove-Item -Path $workPath -Recurse -Force
}

Copy-Item -Path $warPath -Destination (Join-Path $tomcat "webapps\$warName") -Force
if (-not (Test-Path (Join-Path $tomcat "webapps\$warName"))) {
    Fail "Не удалось скопировать WAR в папку webapps. Если Tomcat установлен в Program Files, запустите скрипт от имени администратора."
}

Write-Host "      Запускаю Tomcat..."
& (Join-Path $tomcat "bin\startup.bat")

# ---------- 5. Ожидание и браузер ----------

Write-Step 5 "Ожидание ответа сервера..."

$ready = $false
for ($attempt = 1; $attempt -le 45; $attempt++) {
    try {
        $response = Invoke-WebRequest -Uri $url -UseBasicParsing -TimeoutSec 2
        if ($response.StatusCode -eq 200) {
            $ready = $true
            break
        }
    } catch {
        # Сервер ещё загружается — ждём дальше.
    }
    Start-Sleep -Seconds 1
}

if (-not $ready) {
    if (Get-NetTCPConnection -LocalPort 8080 -State Listen -ErrorAction SilentlyContinue) {
        Write-Host "      Порт 8080 занят другим процессом."
    }

    Write-Host "      Последние строки журнала Tomcat:"
    $log = Get-ChildItem (Join-Path $tomcat "logs") -Filter "catalina.*.log" -ErrorAction SilentlyContinue |
        Sort-Object LastWriteTime | Select-Object -Last 1
    if ($log) {
        Get-Content $log.FullName -Tail 30
    }

    Fail "Сервер не ответил за 45 секунд."
}

if (-not $env:NO_BROWSER) {
    # Метка версии в адресе заставляет браузер открыть свежую страницу,
    # а не старую копию из кэша.
    $openUrl = $url + "?v=" + [DateTimeOffset]::UtcNow.ToUnixTimeSeconds()
    Start-Process $openUrl
}

Write-Host ""
Write-Host "============================================================" -ForegroundColor Green
Write-Host "  ГОТОВО" -ForegroundColor Green
Write-Host "============================================================" -ForegroundColor Green
Write-Host "  Адрес:  $url"
Write-Host "  Вход:   admin / admin123"
Write-Host ""
Write-Host "  Окно Tomcat закрывать нельзя — это и есть сервер."
Write-Host "  Остановить сервер: stop.bat"
Write-Host "============================================================" -ForegroundColor Green
Write-Host ""

Start-Sleep -Seconds 8
exit 0
