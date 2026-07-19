# BananaBillPro - Start All Microservices
# Sets environment variables and launches each service

# --- Environment Variables ---
$env:JWT_SECRET = "5UinBSQwNTFzFAK/ZcqSysffaByk4uj32XSbGDAtZN1NJiFvR29V62SHVQsRUCAz"
$env:JWT_ACCESS_EXPIRATION = "900000"
$env:JWT_REFRESH_EXPIRATION = "604800000"
$env:MONGODB_URI = "mongodb://127.0.0.1:27017/banana_bill_learning"
$env:MONGODB_DATABASE = "banana_bill_learning"
$env:REDIS_HOST = "127.0.0.1"
$env:REDIS_PORT = "6379"
$env:REDIS_PASSWORD = ""
$env:SPRING_RABBITMQ_HOST = "127.0.0.1"
$env:SPRING_RABBITMQ_PORT = "5672"
$env:SPRING_RABBITMQ_USERNAME = "guest"
$env:SPRING_RABBITMQ_PASSWORD = "guest"
$env:CORS_ORIGINS = "http://localhost:5173,http://localhost:3000"
$env:SPRING_PROFILES_ACTIVE = "dev"

$base = "d:\BananaBillPro\backend"

# Start each service
Write-Host "Starting Gateway (8080)..."
Start-Process java -ArgumentList "-jar","$base\gateway\target\gateway-1.0.0.jar"

Write-Host "Starting Identity Service (8081)..."
Start-Process java -ArgumentList "-jar","$base\identity-service\target\identity-service-1.0.0-exec.jar"

Write-Host "Starting Farmer Service (8082)..."
Start-Process java -ArgumentList "-jar","$base\farmer-service\target\farmer-service-1.0.0-exec.jar"

Write-Host "Starting Billing Service (8083)..."
Start-Process java -ArgumentList "-jar","$base\billing-service\target\billing-service-1.0.0-exec.jar"

Write-Host "Starting Analytics Service (8084)..."
Start-Process java -ArgumentList "-jar","$base\analytics-service\target\analytics-service-1.0.0-exec.jar"

Write-Host "`nAll 5 services launched! Waiting 40 seconds for boot..."
Start-Sleep -Seconds 40

# Health check
@(
    @{Port=8080; Name="Gateway"},
    @{Port=8081; Name="Identity"},
    @{Port=8082; Name="Farmer"},
    @{Port=8083; Name="Billing"},
    @{Port=8084; Name="Analytics"}
) | ForEach-Object {
    $r = (Test-NetConnection -ComputerName localhost -Port $_.Port -WarningAction SilentlyContinue).TcpTestSucceeded
    $s = if ($r) { "RUNNING" } else { "FAILED" }
    Write-Host "$($_.Name) (port $($_.Port)): $s"
}
