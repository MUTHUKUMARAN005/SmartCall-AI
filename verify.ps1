param([switch]$Browser,[switch]$Quick,[switch]$Walkthrough)
$ErrorActionPreference = "Stop"
$env:TEST_PG_PASSWORD = [guid]::NewGuid().ToString("N")
$container = docker run -d --rm --tmpfs /var/lib/postgresql/data -p 127.0.0.1::5432 -e POSTGRES_DB=smartcall_test -e "POSTGRES_PASSWORD=$env:TEST_PG_PASSWORD" postgres:16-alpine
if ($LASTEXITCODE) { throw "Could not start isolated PostgreSQL" }
Push-Location "$PSScriptRoot/backend"
try {
    $env:TEST_PG_PORT = (docker port $container 5432/tcp).Split(":")[-1]
    for ($i=0; $i -lt 60; $i++) {
        docker exec $container pg_isready -h 127.0.0.1 -U postgres -d smartcall_test
        if (!$LASTEXITCODE) { break }
        Start-Sleep 1
    }
    $goals = if ($Quick) { @('-DskipTests','package') } else { @('clean','verify') }
    if ($IsWindows -or $env:OS -eq "Windows_NT") { .\mvnw.cmd -B -ntp @goals }
    else { sh ./mvnw -B -ntp @goals }
    if ($LASTEXITCODE) { throw "Backend verification failed" }
    if ($Browser) {
        docker exec $container createdb -U postgres smartcall_browser
        if ($LASTEXITCODE) { throw "Browser database creation failed" }
        if ($Walkthrough) { node ../checks/walkthrough.cjs }
        else { node ../checks/browser.cjs }
        if ($LASTEXITCODE) { throw "Browser verification failed" }
    }
} finally {
    Pop-Location
    docker stop $container
    Remove-Item Env:TEST_PG_PASSWORD,Env:TEST_PG_PORT
}
