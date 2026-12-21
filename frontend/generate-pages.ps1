# Script to generate all list pages from config
$ErrorActionPreference = "Stop"

Write-Host "=== Generating Frontend Pages ===" -ForegroundColor Cyan

# Read config
$configPath = Join-Path $PSScriptRoot "generate-pages-config.json"
$config = Get-Content $configPath -Raw | ConvertFrom-Json

# Read template
$templatePath = Join-Path $PSScriptRoot "src\templates\list-page-template.html"
$template = Get-Content $templatePath -Raw

$totalGenerated = 0

foreach ($feature in $config.pages) {
    $featureName = $feature.feature
    Write-Host "`nGenerating pages for feature: $featureName" -ForegroundColor Yellow
    
    # Create feature directory
    $featureDir = Join-Path $PSScriptRoot "src\pages\$featureName"
    if (-not (Test-Path $featureDir)) {
        New-Item -ItemType Directory -Path $featureDir -Force | Out-Null
    }
    
    foreach ($page in $feature.pages) {
        $pageName = $page.name
        $className = ($pageName -replace '-', '_') + "_Page"
        $className = (Get-Culture).TextInfo.ToTitleCase($className.ToLower()) -replace '_', ''
        
        Write-Host "  - Generating: $pageName.html" -ForegroundColor Gray
        
        # Build columns JavaScript array
        $columnsJs = "["
        foreach ($col in $page.columns) {
            $columnsJs += "`n                        { "
            $columnsJs += "key: '$($col.key)', label: '$($col.label)'"
            
            # Add render function based on format
            if ($col.format -eq "currency") {
                $columnsJs += ", render: (value) => formatCurrency(value)"
            }
            elseif ($col.format -eq "datetime") {
                $columnsJs += ", render: (value) => formatDateTime(value)"
            }
            elseif ($col.format -eq "date") {
                $columnsJs += ", render: (value) => formatDateTime(value).split(' ')[0]"
            }
            elseif ($col.format -eq "status") {
                $columnsJs += @"
,
                            render: (value) => {
                                const statusConfig = {
                                    'ACTIVE': { label: 'Hoạt động', class: 'bg-green-100 text-green-800' },
                                    'INACTIVE': { label: 'Ngừng hoạt động', class: 'bg-gray-100 text-gray-800' },
                                    'PENDING': { label: 'Chờ xử lý', class: 'bg-yellow-100 text-yellow-800' },
                                    'COMPLETED': { label: 'Hoàn thành', class: 'bg-blue-100 text-blue-800' },
                                    'CANCELLED': { label: 'Đã hủy', class: 'bg-red-100 text-red-800' }
                                };
                                const config = statusConfig[value] || { label: value, class: 'bg-gray-100 text-gray-800' };
                                return ``<span class="px-2 py-1 rounded-full text-xs font-semibold $${config.class}">$${config.label}</span>``;
                            }
"@
            }
            
            $columnsJs += " },"
        }
        $columnsJs += "`n                    ]"
        
        # Build actions JavaScript array
        $actionsJs = "["
        
        if ($page.detailUrl) {
            $actionsJs += @"

                        {
                            label: 'Xem',
                            icon: 'fa-eye',
                            class: 'text-blue-600 hover:text-blue-800',
                            onClick: (row) => {
                                window.location.href = '$($page.detailUrl)?id=' + row.$($page.idField);
                            }
                        },
"@
        }
        
        if ($page.formUrl) {
            $actionsJs += @"

                        {
                            label: 'Sửa',
                            icon: 'fa-edit',
                            class: 'text-green-600 hover:text-green-800',
                            onClick: (row) => {
                                window.location.href = '$($page.formUrl)?id=' + row.$($page.idField);
                            }
                        },
"@
        }
        
        if ($page.deleteApiMethod) {
            $actionsJs += @"

                        {
                            label: 'Xóa',
                            icon: 'fa-trash',
                            class: 'text-red-600 hover:text-red-800',
                            onClick: async (row) => {
                                await this.deleteItem(row.$($page.idField));
                            }
                        }
"@
        }
        
        $actionsJs += "`n                    ]"
        
        # Build add button HTML
        $addButtonHtml = ""
        if ($page.formUrl) {
            $addButtonHtml = @"
<a href="$($page.formUrl)" class="px-4 py-2 bg-blue-600 text-white rounded-lg hover:bg-blue-700">
                            <i class="fas fa-plus mr-2"></i>Thêm mới
                        </a>
"@
        }
        
        # Build breadcrumb
        $breadcrumb = "["
        $breadcrumb += "`n                    { label: '$($page.heading)', url: '/src/pages/$featureName/$pageName.html' }"
        $breadcrumb += "`n                ]"
        
        # Replace placeholders
        $pageContent = $template `
            -replace '{{PAGE_TITLE}}', $page.title `
            -replace '{{CLASS_NAME}}', $className `
            -replace '{{PAGE_HEADING}}', $page.heading `
            -replace '{{PAGE_DESC}}', $page.desc `
            -replace '{{SEARCH_PLACEHOLDER}}', $page.searchPlaceholder `
            -replace '{{ADD_BUTTON}}', $addButtonHtml `
            -replace '{{EXTRA_FILTERS}}', '' `
            -replace '{{BREADCRUMB}}', $breadcrumb `
            -replace '{{API_CALL}}', $page.apiMethod `
            -replace '{{COLUMNS}}', $columnsJs `
            -replace '{{ACTIONS}}', $actionsJs `
            -replace '{{DELETE_API_CALL}}', $page.deleteApiMethod
        
        # Write file
        $outputPath = Join-Path $featureDir "$pageName.html"
        [System.IO.File]::WriteAllText($outputPath, $pageContent, [System.Text.UTF8Encoding]::new($false))
        
        $totalGenerated++
    }
}

Write-Host "`n=== Generation Complete ===" -ForegroundColor Green
Write-Host "Total pages generated: $totalGenerated" -ForegroundColor Green
Write-Host "Pages location: src/pages/" -ForegroundColor Gray
