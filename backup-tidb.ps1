$ErrorActionPreference = "Stop"
Set-Location $PSScriptRoot
New-Item -ItemType Directory -Force -Path backups | Out-Null
$f = "backups\tidb-" + (Get-Date -Format "yyyy-MM-dd-HHmm") + ".sql"
$sec = Read-Host "TiDB root password" -AsSecureString
$env:MYSQL_PWD = [Runtime.InteropServices.Marshal]::PtrToStringAuto([Runtime.InteropServices.Marshal]::SecureStringToBSTR($sec))
& "C:\Program Files\MySQL\MySQL Server 8.0\bin\mysqldump.exe" -h gateway01.eu-central-1.prod.aws.tidbcloud.com -P 4000 -u "8xYaK5bJzP4jg6i.root" --ssl-mode=REQUIRED --default-character-set=utf8mb4 --skip-lock-tables --set-gtid-purged=OFF --column-statistics=0 --no-tablespaces --result-file=$f iyienu
Remove-Item Env:MYSQL_PWD
"Saved: $f  (" + [math]::Round((Get-Item $f).Length / 1KB) + " KB)"
Select-String -Path $f -Pattern "^CREATE TABLE" | Measure-Object | ForEach-Object { "Tables in backup: " + $_.Count }