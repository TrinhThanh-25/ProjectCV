param(
    [ValidateSet('postgres:17-alpine', 'postgres:18-alpine')]
    [string]$PostgresImage = 'postgres:18-alpine',
    [ValidateSet('Feature', 'Regression')]
    [string]$Scope = 'Feature'
)
$ErrorActionPreference = 'Stop'
$repositoryRoot = (Resolve-Path -LiteralPath (Join-Path $PSScriptRoot '..')).Path
$verificationDirectory = Join-Path $repositoryRoot 'target/filtering-verification'
New-Item -ItemType Directory -Path $verificationDirectory -Force | Out-Null

# This is a scoped filtering test project. Primary verify currently has pre-existing missing-method test compilation failures. It does not change pom.xml or delete existing tests,
# or establish a full-suite pass. Run the primary Maven verify separately; see the report.
[xml]$verificationPom = Get-Content -LiteralPath (Join-Path $repositoryRoot 'pom.xml') -Raw
$namespaceUri = 'http://maven.apache.org/POM/4.0.0'
$namespaces = [System.Xml.XmlNamespaceManager]::new($verificationPom.NameTable)
$namespaces.AddNamespace('m', $namespaceUri)
$build = $verificationPom.SelectSingleNode('/m:project/m:build', $namespaces)
function Add-ValueElement($parent, [string]$name, [string]$value) {
    $element = $verificationPom.CreateElement($name, $namespaceUri)
    $element.InnerText = $value
    [void]$parent.AppendChild($element)
}
Add-ValueElement $build 'sourceDirectory' (Join-Path $repositoryRoot 'src/main/java')
Add-ValueElement $build 'testSourceDirectory' (Join-Path $repositoryRoot 'src/test/java')
# A fresh output directory prevents old JUnit XML/classes from a broader selection
# being mistaken for results from this run. Preserve earlier evidence without deletion.
$runDirectory = Join-Path $verificationDirectory ('run-' + [DateTime]::UtcNow.ToString('yyyyMMddHHmmssfff'))
Add-ValueElement $build 'directory' $runDirectory
foreach ($resource in @(@('resources', 'resource', 'src/main/resources'), @('testResources', 'testResource', 'src/test/resources'))) {
    $group = $verificationPom.CreateElement($resource[0], $namespaceUri)
    $entry = $verificationPom.CreateElement($resource[1], $namespaceUri)
    Add-ValueElement $entry 'directory' (Join-Path $repositoryRoot $resource[2])
    [void]$group.AppendChild($entry)
    [void]$build.AppendChild($group)
}
$config = $verificationPom.SelectSingleNode("//m:execution[m:id='default-testCompile']/m:configuration", $namespaces)
if ($null -eq $config) { throw 'Expected compiler test execution was not found; inspect the primary POM.' }
$includes = $verificationPom.CreateElement('testIncludes', $namespaceUri)
$patterns = @('**/config/*.java', '**/fixture/**/*.java', '**/testdata/**/*.java',
    '**/common/service/FilteringServiceIT.java', '**/common/service/FilteringMigrationRepositoryIT.java', '**/common/service/PaginationServiceIT.java',
    '**/common/pagination/*Test.java', '**/common/validation/FilterContractTest.java',
    '**/common/controller/FilterControllerTest.java', '**/common/controller/FilteringControllerIT.java', '**/promotion/util/*Test.java',
    '**/order/service/CheckoutServiceIT.java')
if ($Scope -eq 'Regression') {
    $patterns += @('**/catalog/controller/ProductControllerIT.java', '**/engagement/controller/ProductReviewControllerIT.java',
        '**/engagement/controller/WishlistControllerIT.java', '**/promotion/controller/VoucherControllerIT.java',
        '**/promotion/controller/ShopVoucherControllerIT.java', '**/order/controller/OrderControllerIT.java')
}
foreach ($pattern in $patterns) { Add-ValueElement $includes 'testInclude' $pattern }
[void]$config.AppendChild($includes)
$pomPath = Join-Path $verificationDirectory 'pom.xml'
$verificationPom.Save($pomPath)
$unitTests = 'PaginationSupportTest,FilterContractTest,FilterControllerTest,VoucherUtilsTest,VoucherDiscountCalculatorTest'
$integrationTests = 'FilteringServiceIT,FilteringMigrationRepositoryIT,FilteringControllerIT,PaginationServiceIT,CheckoutServiceIT'
if ($Scope -eq 'Regression') {
    $integrationTests += ',ProductControllerIT,ProductReviewControllerIT,WishlistControllerIT,VoucherControllerIT,ShopVoucherControllerIT,OrderControllerIT'
}
Push-Location -LiteralPath $repositoryRoot
try {
    & (Join-Path $repositoryRoot 'mvnw.cmd') -o -B -f $pomPath "-Dtest=$unitTests" "-Dit.test=$integrationTests" "-Dtest.postgres.image=$PostgresImage" verify
    $verificationExitCode = $LASTEXITCODE
} finally {
    Pop-Location
}
exit $verificationExitCode
