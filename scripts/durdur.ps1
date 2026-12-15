# baslat.bat ile açılan backend ve frontend pencerelerini kapatır. Veritabanına dokunmaz.
$pencereler = Get-CimInstance Win32_Process -Filter "Name='cmd.exe'" |
    Where-Object { $_.CommandLine -match 'title Justwatch (Backend|Frontend)' }
foreach ($p in $pencereler) { cmd /c "taskkill /PID $($p.ProcessId) /T /F >nul 2>nul" }
Start-Sleep 2

foreach ($port in 8084, 3000) {
    if (Get-NetTCPConnection -State Listen -LocalPort $port -ErrorAction SilentlyContinue) {
        Write-Host "$port portu hâlâ açık: STS, VS Code veya başka bir pencereden başlatılmış olabilir, oradan kapat." -ForegroundColor Yellow
    } else {
        Write-Host "$port kapalı." -ForegroundColor Green
    }
}
Write-Host 'Veritabanı Docker içinde açık kaldı, filmler güvende.'