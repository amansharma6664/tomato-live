# Mock payment provider: sends a signed webhook
param([Parameter(Mandatory)][long]$OrderId, [Parameter(Mandatory)][decimal]$Amount,
      [string]$EventId = "evt_$(Get-Random)", [string]$BaseUrl = "http://localhost:8080",
      [string]$Secret = "whsec_aiopen_r2_test")

$value = $Amount.ToString([Globalization.CultureInfo]::InvariantCulture)
$body = "{`"id`":`"$EventId`",`"type`":`"payment.succeeded`",`"data`":{`"order_id`":$OrderId,`"amount`":$value}}"
$t = [DateTimeOffset]::UtcNow.ToUnixTimeSeconds()
$hmac = [Security.Cryptography.HMACSHA256]::new([Text.Encoding]::UTF8.GetBytes($Secret))
$v1 = -join ($hmac.ComputeHash([Text.Encoding]::UTF8.GetBytes("$t.$body")) | ForEach-Object { $_.ToString("x2") })

Invoke-RestMethod -Method Post -Uri "$BaseUrl/api/payments/webhook" -ContentType "application/json" `
    -Headers @{ "X-Signature" = "t=$t,v1=$v1" } -Body $body
