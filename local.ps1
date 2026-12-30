#requires -Version 5.1
param(
  [ValidateSet('start','stop','build','db','test','env','stop-app','browser-test')][string]$Action='start',
  [string]$MysqlHome='D:\soft\Mysql\mysql-8.0.46-winx64',
  [string]$RedisHome='D:\soft\Redis\Redis-8.2.3-Windows-x64-cygwin-with-Service',
  [string]$Maven='D:\soft\Maven\apache-maven-3.9.16\bin\mvn.cmd'
)
$ErrorActionPreference='Stop'
Set-Location -LiteralPath $PSScriptRoot
$state=Join-Path $PSScriptRoot '.local'
New-Item -ItemType Directory -Force -Path "$state/tmp" | Out-Null
$env:TEMP="$state/tmp"
$env:TMP=$env:TEMP
$env:npm_config_cache="$state/npm-cache"
$env:MAVEN_OPTS="-Djava.io.tmpdir=$state/tmp -Dmaven.repo.local=$state/m2 -Duser.home=$state"
if (-not $env:JAVA_HOME) { $env:JAVA_HOME=Split-Path -Parent (Split-Path -Parent (Get-Command java.exe).Source) }
if (-not (Test-Path $Maven)) { $Maven='mvn.cmd' }
# Isolate Maven from global repositories and mirrors during the local demo.
$settings="$state/settings.xml"
if (-not (Test-Path $settings)) { '<settings xmlns="http://maven.apache.org/SETTINGS/1.0.0"></settings>' | Set-Content $settings }
if ($Action -eq 'build' -or $Action -eq 'start' -and -not (Test-Path 'server/target/zhixu-1.10.0.jar')) {
  npm.cmd --prefix web ci --no-fund
  if ($LASTEXITCODE) { throw 'npm ci failed' }
  npm.cmd --prefix web run build
  if ($LASTEXITCODE) { throw 'Web build failed' }
  & $Maven -B -ntp -gs $settings -f server/pom.xml clean package
  if ($LASTEXITCODE) { throw 'Server build failed' }
  if ($Action -eq 'build') { return }
}
function New-LocalPassword {
  $bytes = New-Object byte[] 16
  $generator = [Security.Cryptography.RandomNumberGenerator]::Create()
  try { $generator.GetBytes($bytes); [BitConverter]::ToString($bytes).Replace('-','') }
  finally { $generator.Dispose() }
}
if (-not (Test-Path "$state/secrets.json")) {
  if ($Action -eq 'stop') { return }
  @{ database=New-LocalPassword; root=New-LocalPassword; redis=New-LocalPassword; admin=New-LocalPassword } |
    ConvertTo-Json | Set-Content "$state/secrets.json" -Encoding ascii
}
$keys=Get-Content "$state/secrets.json" -Raw | ConvertFrom-Json
if (-not (Test-Path "$state/admin.txt")) {
  @("Local demo only","http://127.0.0.1:18086","Username: admin","Initial password: $($keys.admin)") |
    Set-Content "$state/admin.txt" -Encoding ascii
}
$env:DB_HOST='127.0.0.1'
$env:REDIS_HOST='127.0.0.1'
$env:DB_PASS=$keys.database
$env:DB_USER='zhixu'
$env:DB_PORT='13386'
$env:DB_NAME='zhixu'
$env:REDIS_PORT='16386'
$env:REDIS_PASS=$keys.redis
$env:ADMIN_PASSWORD=$keys.admin
$env:DEMO_DATA='true'
$env:BLOG_OWNER='admin'
$env:SERVER_PORT='18086'
$env:SERVER_ADDRESS='127.0.0.1'
$env:SECURE_COOKIE='false'
if ($Action -eq 'env') { return }
if ($Action -eq 'browser-test') {
  $env:ZX_E2E_PASSWORD=$keys.admin
  if (-not $env:ZX_BROWSER) { $env:ZX_BROWSER='C:/Program Files (x86)/Microsoft/Edge/Application/msedge.exe' }
  Push-Location web
  try {
    & ./node_modules/.bin/playwright.cmd test --reporter=list
    if ($LASTEXITCODE) { throw 'Browser tests failed' }
  } finally { Pop-Location }
  return
}
function Get-LocalProcess([string]$Name,[string]$File) {
  if (Test-Path "$state/$Name.process") {
    $info=Get-Content "$state/$Name.process" -Raw | ConvertFrom-Json
    $process=Get-Process -Id $info.id -ErrorAction SilentlyContinue
    if ($process -and $process.Path -eq (Get-Item $File).FullName -and $process.StartTime.ToFileTimeUtc().ToString() -eq $info.started) { return $process }
  }
}
function Start-LocalService([string]$Name,[string]$File,[string[]]$Arguments,[int]$Port) {
  if (Get-LocalProcess $Name $File) { return }
  $inUse=[Net.NetworkInformation.IPGlobalProperties]::GetIPGlobalProperties().GetActiveTcpListeners()
  if ($Port -in $inUse.Port) { throw "Port $Port already in use" }
  $child=Start-Process -FilePath $File -WindowStyle Hidden -WorkingDirectory $state -ArgumentList $Arguments -RedirectStandardError "$state/$Name.err" -RedirectStandardOutput "$state/$Name.log" -PassThru
  @{id=$child.Id;started=$child.StartTime.ToFileTimeUtc().ToString()} | ConvertTo-Json | Set-Content "$state/$Name.process"
  for ($i=0;$i -lt 150;$i++) {
    if ($child.HasExited) { throw "Check .local/$Name.err and .local/$Name.log" }
    $client=[Net.Sockets.TcpClient]::new()
    try { $client.Connect('127.0.0.1',$Port); Write-Host "$Name ready on $Port"; return }
    catch { Start-Sleep -Milliseconds 400 } finally { $client.Dispose() }
  }
  throw "$Name startup timed out"
}
$java="$env:JAVA_HOME/bin/java.exe"
$mysql="$MysqlHome/bin/mysqld.exe"
$redis="$RedisHome/redis-server.exe"
if ($Action -in @('stop','stop-app')) {
  $app=Get-LocalProcess app $java
  if ($app) { $app.Kill(); $app.WaitForExit(15000) | Out-Null }
  if ($Action -eq 'stop-app') { return }
  $db=Get-LocalProcess mysql $mysql
  if ($db) {
    $env:MYSQL_PWD=$keys.root
    try { & "$MysqlHome/bin/mysqladmin.exe" --no-defaults -h 127.0.0.1 -P 13386 -u root shutdown }
    finally { Remove-Item Env:MYSQL_PWD }
    $db.WaitForExit(25000) | Out-Null
  }
  $cache=Get-LocalProcess redis $redis
  if ($cache) {
    $env:REDISCLI_AUTH=$keys.redis
    try { & "$RedisHome/redis-cli.exe" -h 127.0.0.1 -p 16386 shutdown nosave }
    finally { Remove-Item Env:REDISCLI_AUTH }
  }
  return
}
$dbArgs=@('--no-defaults',"--basedir=$MysqlHome","--datadir=$state/mysql","--tmpdir=$state/tmp",'--secure-file-priv=NULL','--console')
if (-not (Test-Path "$state/mysql/mysql")) {
  & $mysql @dbArgs --initialize-insecure
  if ($LASTEXITCODE) { throw 'MySQL initialization failed' }
  @"
ALTER USER 'root'@'localhost' IDENTIFIED BY '$($keys.root)';
CREATE DATABASE IF NOT EXISTS zhixu CHARACTER SET utf8mb4;
CREATE DATABASE IF NOT EXISTS zhixu_test CHARACTER SET utf8mb4;
CREATE USER IF NOT EXISTS 'zhixu'@'127.0.0.1' IDENTIFIED BY '$($keys.database)';
GRANT ALL ON zhixu.* TO 'zhixu'@'127.0.0.1';
GRANT ALL ON zhixu_test.* TO 'zhixu'@'127.0.0.1';
"@ | Set-Content "$state/initialize.sql" -Encoding ascii
}
$dbArgs+=@('--bind-address=127.0.0.1','--port=13386','--mysqlx=OFF','--skip-log-bin','--innodb-buffer-pool-size=128M')
if (Test-Path "$state/initialize.sql") { $dbArgs+="--init-file=$state/initialize.sql" }
Start-LocalService mysql $mysql $dbArgs 13386
if (Test-Path "$state/initialize.sql") { Remove-Item -LiteralPath "$state/initialize.sql" }
@"
bind 127.0.0.1
port 16386
protected-mode yes
requirepass $($keys.redis)
save ""
appendonly no
maxmemory 64mb
maxmemory-policy allkeys-lru
"@ | Set-Content "$state/cache.conf" -Encoding ascii
Start-LocalService redis $redis @('cache.conf') 16386
if ($Action -eq 'test') {
  $env:DB_NAME='zhixu_test'
  $env:DEMO_DATA='false'
  $env:ZX_INTEGRATION='true'
  & $Maven -B -ntp -gs $settings -f server/pom.xml test
  if ($LASTEXITCODE) { throw 'Tests failed' }
}
if ($Action -eq 'start') {
  Start-LocalService app $java @("-Djava.io.tmpdir=$state/tmp",'-jar',"$PSScriptRoot/server/target/zhixu-1.10.0.jar") 18086
  for ($i=0;$i -lt 40;$i++) {
    try {
      $health=Invoke-RestMethod 'http://127.0.0.1:18086/actuator/health' -TimeoutSec 3
      if ($health.status -eq 'UP') { break }
    } catch { Start-Sleep -Milliseconds 500 }
  }
  if ($health.status -ne 'UP') { throw 'Check .local/app.log' }
  Write-Host 'http://127.0.0.1:18086  admin  (initial password in .local/admin.txt)'
}
