# ============================================================
#  Остановка Tomcat 10.1 для учебного приложения.
#  Если Tomcat лежит в другом месте, задайте TOMCAT_HOME.
# ============================================================

[Console]::OutputEncoding = [System.Text.Encoding]::UTF8
$OutputEncoding = [System.Text.Encoding]::UTF8

$url = "http://localhost:8080/dostoevsky-library/"

$candidates = @()
if ($env:TOMCAT_HOME) { $candidates += $env:TOMCAT_HOME }
$candidates += "C:\Users\user\AppData\Local\Temp\opencode\tomcat\apache-tomcat-10.1.63"
$candidates += "C:\Program Files\Apache Software Foundation\Tomcat 10.1"

$tomcat = $null
foreach ($candidate in $candidates) {
    if ($candidate -and (Test-Path (Join-Path $candidate "bin\shutdown.bat"))) {
        $tomcat = $candidate
        break
    }
}

if (-not $tomcat) {
    Write-Host "[ОШИБКА] Tomcat 10.1 не найден." -ForegroundColor Red
    Write-Host "Задайте переменную TOMCAT_HOME, например: `$env:TOMCAT_HOME = 'D:\tomcat'"
    exit 1
}

Write-Host ""
Write-Host "Останавливаю Tomcat: $tomcat"

$env:CATALINA_HOME = $tomcat
$env:CATALINA_BASE = $tomcat

& (Join-Path $tomcat "bin\shutdown.bat")

Start-Sleep -Seconds 4

try {
    $null = Invoke-WebRequest -Uri $url -UseBasicParsing -TimeoutSec 2
    Write-Host "Сервер ещё отвечает. Подождите несколько секунд или закройте окно Tomcat." -ForegroundColor Yellow
} catch {
    Write-Host "Tomcat остановлен." -ForegroundColor Green
}

Write-Host ""
Start-Sleep -Seconds 3
exit 0
