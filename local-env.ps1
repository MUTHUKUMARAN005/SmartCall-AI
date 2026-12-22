# Run locally once. Refuse to overwrite an existing private configuration.
$ErrorActionPreference = "Stop"
$file = Join-Path $PSScriptRoot '.env'
$rng = [Security.Cryptography.RandomNumberGenerator]::Create()
try {
    # Draw 27 random bits and reject values outside the 90 million possible PINs.
    $pinBytes = [byte[]]::new(4)
    do {
        $rng.GetBytes($pinBytes)
        $candidate = [BitConverter]::ToUInt32($pinBytes, 0) -band 0x07FFFFFF
    } while ($candidate -ge 90000000)
    $pin = 10000000 + $candidate

    $passwordBytes = [byte[]]::new(24)
    $rng.GetBytes($passwordBytes)
    $password = [BitConverter]::ToString($passwordBytes).Replace('-', '')
} finally {
    $rng.Dispose()
}
$stream = [IO.File]::Open($file,[IO.FileMode]::CreateNew,[IO.FileAccess]::Write)
try {
    $data = [Text.Encoding]::UTF8.GetBytes("DB_USER=smartcall`nDB_PASSWORD=$password`nAPP_PIN=$pin`n")
    $stream.Write($data,0,$data.Length)
} finally {
    $stream.Dispose()
}
Write-Output 'Created private .env. Open it locally to read your PIN.'
