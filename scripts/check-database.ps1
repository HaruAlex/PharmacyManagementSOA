#!/usr/bin/env pwsh
<#
.SYNOPSIS
    Kiểm tra database có dữ liệu không
#>

param(
    [string]$Server = "localhost",
    [string]$Database = "PharmacyManagementSOA",
    [string]$Username = "",
    [string]$Password = ""
)

Write-Host "=====================================" -ForegroundColor Cyan
Write-Host "DATABASE CHECK" -ForegroundColor Cyan
Write-Host "=====================================" -ForegroundColor Cyan
Write-Host ""

# Build connection string
if ($Username -and $Password) {
    $connectionString = "Server=$Server;Database=$Database;User Id=$Username;Password=$Password;TrustServerCertificate=True;"
} else {
    $connectionString = "Server=$Server;Database=$Database;Integrated Security=True;TrustServerCertificate=True;"
}

Write-Host "Connecting to: $Server/$Database" -ForegroundColor Yellow
Write-Host ""

try {
    # Load SQL Server assembly
    Add-Type -AssemblyName "System.Data"
    
    # Create connection
    $connection = New-Object System.Data.SqlClient.SqlConnection
    $connection.ConnectionString = $connectionString
    $connection.Open()
    
    Write-Host "✓ Connected to database" -ForegroundColor Green
    Write-Host ""
    
    # Check tables
    $tables = @(
        @{Schema="catalog"; Table="Drugs"; Description="Thuốc"},
        @{Schema="catalog"; Table="Suppliers"; Description="Nhà cung cấp"},
        @{Schema="catalog"; Table="Customers"; Description="Khách hàng"},
        @{Schema="catalog"; Table="Branches"; Description="Chi nhánh"},
        @{Schema="auth"; Table="Users"; Description="Người dùng"}
    )
    
    $allEmpty = $true
    
    foreach ($tbl in $tables) {
        $query = "SELECT COUNT(*) FROM [$($tbl.Schema)].[$($tbl.Table)]"
        $command = New-Object System.Data.SqlClient.SqlCommand($query, $connection)
        $count = $command.ExecuteScalar()
        
        if ($count -gt 0) {
            Write-Host "✓ $($tbl.Description): $count rows" -ForegroundColor Green
            $allEmpty = $false
        } else {
            Write-Host "✗ $($tbl.Description): TRỐNG" -ForegroundColor Red
        }
    }
    
    Write-Host ""
    
    if ($allEmpty) {
        Write-Host "⚠️  DATABASE HOÀN TOÀN TRỐNG!" -ForegroundColor Red
        Write-Host ""
        Write-Host "Giải pháp:" -ForegroundColor Yellow
        Write-Host "1. Chạy seed data SQL:" -ForegroundColor White
        Write-Host "   sqlcmd -S $Server -d $Database -i docs/database/02_seed_data.sql" -ForegroundColor Gray
        Write-Host ""
        Write-Host "2. Hoặc import từ SSMS:" -ForegroundColor White
        Write-Host "   - Mở SQL Server Management Studio" -ForegroundColor Gray
        Write-Host "   - File > Open > docs/database/02_seed_data.sql" -ForegroundColor Gray
        Write-Host "   - Execute" -ForegroundColor Gray
    } else {
        Write-Host "✓ Database có dữ liệu" -ForegroundColor Green
        
        # Sample drugs
        Write-Host ""
        Write-Host "Sample drugs (top 5):" -ForegroundColor Cyan
        $query = "SELECT TOP 5 DrugId, DrugCode, DrugName, SellingPrice FROM catalog.Drugs ORDER BY DrugId"
        $command = New-Object System.Data.SqlClient.SqlCommand($query, $connection)
        $reader = $command.ExecuteReader()
        
        while ($reader.Read()) {
            Write-Host "  [$($reader['DrugId'])] $($reader['DrugCode']) - $($reader['DrugName']) - $($reader['SellingPrice']) VND" -ForegroundColor White
        }
        $reader.Close()
    }
    
    $connection.Close()
    
} catch {
    Write-Host "Database connection failed!" -ForegroundColor Red
    Write-Host "Error: $($_.Exception.Message)" -ForegroundColor Yellow
    Write-Host ""
    Write-Host "Check:" -ForegroundColor Yellow
    Write-Host "1. SQL Server running?" -ForegroundColor White
    Write-Host "2. Database created?" -ForegroundColor White
    Write-Host "3. Connection string correct?" -ForegroundColor White
    Write-Host ""
    Write-Host "Try with Windows Authentication:" -ForegroundColor White
    Write-Host "  .\scripts\check-database.ps1" -ForegroundColor Gray
    Write-Host ""
    Write-Host "Or with SQL Authentication:" -ForegroundColor White
    Write-Host "  .\scripts\check-database.ps1 -Username sa -Password yourpassword" -ForegroundColor Gray
}

Write-Host ""
Write-Host "=====================================" -ForegroundColor Cyan
