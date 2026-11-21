$ErrorActionPreference = 'Stop'
Push-Location (Split-Path $PSScriptRoot -Parent)
try {
    & mvn -B dependency:tree '-DoutputFile=target/security-dependencies.txt'
    if ($LASTEXITCODE -ne 0) { throw 'No se pudo resolver el arbol de dependencias' }
    $queries = @(Get-Content target/security-dependencies.txt | ForEach-Object {
        if ($_ -match '([\w.\-]+):([\w.\-]+):jar:([^:\s]+):(?:compile|runtime|test|provided)') {
            @{ package = @{ ecosystem = 'Maven'; name = "$($Matches[1]):$($Matches[2])" }; version = $Matches[3] }
        }
    })
    if ($queries.Count -eq 0) { throw 'El arbol no contiene dependencias analizables' }
    $body = @{queries = $queries} | ConvertTo-Json -Depth 6
    $response = Invoke-RestMethod -Method Post -Uri https://api.osv.dev/v1/querybatch -ContentType application/json -Body $body -TimeoutSec 60
    if ($response.results.Count -ne $queries.Count) { throw 'Respuesta OSV incompleta' }
    $findings = @(for ($index = 0; $index -lt $queries.Count; $index++) {
        if ($response.results[$index].error) { throw 'OSV devolvio un error al consultar un paquete' }
        if ($response.results[$index].vulns) {
            @{ package = $queries[$index].package.name; version = $queries[$index].version; vulnerabilities = $response.results[$index].vulns }
        }
    })
    @{ scanned = $queries.Count; resultsReceived = $response.results.Count; findings = $findings; scannedAt = (Get-Date -Format o) } |
        ConvertTo-Json -Depth 12 | Set-Content target/security-osv.json
    Write-Output "OSV: $($queries.Count) dependencias consultadas, $($findings.Count) paquetes con avisos. Informe: target/security-osv.json"
    Write-Output 'Cobertura limitada a OSV: contrastar tambien avisos del fabricante y del escaner Mend; cero resultados no garantiza ausencia de vulnerabilidades.'
    if ($findings.Count -gt 0) { throw 'Se encontraron avisos de vulnerabilidad; revisar el informe' }
} finally {
    Pop-Location
}
