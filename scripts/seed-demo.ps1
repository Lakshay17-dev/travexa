param([string]$Base = "http://localhost:8080")
$ErrorActionPreference = "Stop"
$pw = 'Passw0rd!23'

function Json($o) { $o | ConvertTo-Json -Depth 6 }

function Register($email, $name) {
    try {
        Invoke-RestMethod -Method Post "$Base/api/v1/auth/register" `
            -ContentType application/json `
            -Body (Json @{ email = $email; password = $pw; fullName = $name }) | Out-Null
    } catch { }
}

function Login($email) {
    $t = Invoke-RestMethod -Method Post "$Base/api/v1/auth/login" `
        -ContentType application/json `
        -Body (Json @{ email = $email; password = $pw })
    if (-not $t.accessToken) { throw "Login failed: $email" }
    @{ Authorization = "Bearer $($t.accessToken)" }
}

$people = @(
    @('aman@example.com', 'Aman Verma'),
    @('riya@example.com', 'Riya Sharma'),
    @('karan@example.com', 'Karan Mehta'),
    @('meera@example.com', 'Meera Iyer')
)

$people | ForEach-Object { Register $_[0] $_[1] }

$h = @{}
$people | ForEach-Object { $h[$_[0]] = Login $_[0] }

$trip = Invoke-RestMethod -Method Post "$Base/api/v1/trips" `
    -Headers $h['aman@example.com'] `
    -ContentType application/json `
    -Body (Json @{
        name = 'Goa Demo'
        destination = 'Goa'
        startDate = '2027-01-10'
        endDate = '2027-01-14'
    })

if (-not $trip.id) { throw "Trip creation failed." }

foreach ($p in $people[1..3]) {
    Invoke-RestMethod -Method Post "$Base/api/v1/trips/$($trip.id)/invitations" `
        -Headers $h['aman@example.com'] `
        -ContentType application/json `
        -Body (Json @{ email = $p[0]; role = 'EDITOR' }) | Out-Null

    Start-Sleep -Seconds 1

    $payload = docker exec travexa-postgres psql -U travexa -d travexa_trip -t -A -c `
        "select payload from outbox_events where payload like '%$($p[0])%' and payload like '%INVITATION_CREATED%' order by created_at desc limit 1"

    if ($LASTEXITCODE -ne 0 -or -not $payload) {
        throw "Could not retrieve invitation payload for $($p[0])."
    }

    $token = ($payload | ConvertFrom-Json).data.inviteToken
    if (-not $token) { throw "Invitation token missing for $($p[0])." }

    Invoke-RestMethod -Method Post "$Base/api/v1/invitations/accept" `
        -Headers $h[$p[0]] `
        -ContentType application/json `
        -Body (Json @{ token = $token }) | Out-Null
}

$members = Invoke-RestMethod "$Base/api/v1/trips/$($trip.id)/members" `
    -Headers $h['aman@example.com']

if ($members.Count -ne 4) {
    throw "Expected four members; found $($members.Count)."
}

$id = @{}
$members | ForEach-Object { $id[$_.fullName.Split(' ')[0]] = $_.userId }

Write-Host "Trip $($trip.id) created with $($members.Count) members."
Write-Host "Variables ready: `$h, `$trip, `$id"