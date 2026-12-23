# load-tests/seed-users.ps1
param([int]$count = 200)
$base = "http://localhost:8081"
$csv  = Join-Path $PSScriptRoot "src/test/resources/users.csv"

# создаём папку на случай, если её нет
New-Item -ItemType Directory -Path (Split-Path $csv) -Force | Out-Null

"login,password" | Out-File $csv -Encoding utf8
for ($i = 1; $i -le $count; $i++) {
    $login = "loaduser$i"
    $pwd   = "Passw0rd$i"
    $body  = @{ login = $login; password = $pwd } | ConvertTo-Json
    try {
        Invoke-RestMethod -Method Post -Uri "$base/api/v1/auth/register" `
            -Body $body -ContentType "application/json" -ErrorAction Stop | Out-Null
    } catch {
        # пользователь уже есть — пропускаем
    }
    "$login,$pwd" | Add-Content $csv -Encoding utf8
}
Write-Host "Создано $count пользователей → $csv"