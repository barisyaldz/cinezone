# Veritabanı, backend ve frontend'i sırayla açar, sonra siteyi tarayıcıda gösterir.
# Çift tıklamak için: C:\api\baslat.bat
$kok = Split-Path $PSScriptRoot -Parent
$site = 'http://localhost:3000'
$saglik = 'http://localhost:8084/health'

function Test-Adres($url) {
    try { (Invoke-WebRequest $url -UseBasicParsing -TimeoutSec 5).StatusCode -eq 200 } catch { $false }
}
function Test-Komut($komut) { cmd /c "$komut >nul 2>nul"; $LASTEXITCODE -eq 0 }
function Test-Port($port) { [bool](Get-NetTCPConnection -State Listen -LocalPort $port -ErrorAction SilentlyContinue) }
function Wait-Icin([scriptblock]$kosul, [int]$saniye, [string]$hata) {
    $bitis = (Get-Date).AddSeconds($saniye)
    while (-not (& $kosul)) {
        if ((Get-Date) -gt $bitis) { Stop-Hata $hata }
        Write-Host '.' -NoNewline
        Start-Sleep 2
    }
    Write-Host ' hazır' -ForegroundColor Green
}
function Stop-Hata($mesaj) {
    Write-Host "`nHATA: $mesaj" -ForegroundColor Red
    exit 1
}

Write-Host '1/4 Docker ' -NoNewline
if (-not (Test-Komut 'docker info')) {
    Start-Process "$env:ProgramFiles\Docker\Docker\Docker Desktop.exe"
}
Wait-Icin { Test-Komut 'docker info' } 240 'Docker Desktop açılmadı. Elle açıp tekrar dene.'

Write-Host '2/4 Veritabanı ' -NoNewline
if (-not (Test-Komut 'docker start justwatch-db')) {
    Stop-Hata 'justwatch-db konteyneri başlatılamadı. Docker Desktop > Containers bölümüne bak.'
}
Wait-Icin { Test-Komut 'docker exec justwatch-db pg_isready -h 127.0.0.1 -U jwuser -d justwatch' } 90 'Veritabanı cevap vermiyor.'

Write-Host '3/4 Backend ' -NoNewline
if (-not (Test-Adres $saglik)) {
    if (Test-Port 8084) { Stop-Hata '8084 portunu başka bir program kullanıyor.' }
    $env:SPRING_JPA_SHOW_SQL = 'false'
    Start-Process cmd -WorkingDirectory $kok -ArgumentList '/c "title Justwatch Backend & mvn spring-boot:run || pause"'
}
Wait-Icin { Test-Adres $saglik } 240 'Backend açılmadı. "Justwatch Backend" penceresindeki hataya bak.'

Write-Host '4/4 Frontend ' -NoNewline
if (-not (Test-Adres $site)) {
    if (Test-Port 3000) { Stop-Hata '3000 portunu başka bir program kullanıyor.' }
    $komut = 'npm run dev'
    if (-not (Test-Path "$kok\frontend\node_modules")) { $komut = 'npm install && npm run dev' }
    Start-Process cmd -WorkingDirectory "$kok\frontend" -ArgumentList "/c `"title Justwatch Frontend & $komut || pause`""
}
Wait-Icin { Test-Adres $site } 240 'Frontend açılmadı. "Justwatch Frontend" penceresindeki hataya bak.'

Start-Process $site
Write-Host "`nSite açıldı: $site" -ForegroundColor Green
Write-Host 'Kapatmak için durdur.bat dosyasına çift tıkla.'