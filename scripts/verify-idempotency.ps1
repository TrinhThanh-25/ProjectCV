param(
    [ValidateSet('postgres:17-alpine', 'postgres:18-alpine')]
    [string]$PostgresImage = 'postgres:18-alpine',
    [ValidateSet('Feature', 'Regression')]
    [string]$Scope = 'Feature'
)
$ErrorActionPreference = 'Stop'
$repositoryRoot = (Resolve-Path -LiteralPath (Join-Path $PSScriptRoot '..')).Path
$verificationDirectory = Join-Path $repositoryRoot 'target/idempotency-verification'
New-Item -ItemType Directory -Path $verificationDirectory -Force | Out-Null

# This is a scoped test project. It does not change pom.xml, exclude/delete existing tests,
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
foreach ($pattern in @('**/idempotency/**/*.java', '**/config/*.java', '**/fixture/**/*.java', '**/testdata/**/*.java',
    '**/cart/**/*.java', '**/order/**/*.java', '**/payment/**/*.java', '**/engagement/**/*.java',
    '**/user/controller/AddressController*.java', '**/user/service/AddressService*.java',
    '**/auth/controller/AuthenticationController*.java', '**/e2e/*.java', '**/ratelimit/InitialRateLimitConfigTest.java')) {
    Add-ValueElement $includes 'testInclude' $pattern
}
[void]$config.AppendChild($includes)
$pomPath = Join-Path $verificationDirectory 'pom.xml'
$verificationPom.Save($pomPath)
$unitTests = 'Idempotency*Test'
$integrationTests = '*Idempotency*IT,CartCommandControllerIT,ProtectedOperationsControllerIT'
if ($Scope -eq 'Regression') {
    $unitTests += ',CartItemServiceImplTest,CartServiceImplTest,CartControllerTest,OrderControllerTest,AddressControllerTest,OrderItemReviewControllerTest,AuthenticationControllerTest,InitialRateLimitConfigTest'
    $integrationTests += ',CartControllerIT,CartItemServiceIT,CartServiceIT,OrderControllerIT,AddressControllerIT,OrderItemReviewControllerIT,AuthenticationControllerIT,CheckoutPaymentFlowIT'
}
Push-Location -LiteralPath $repositoryRoot
try {
    & (Join-Path $repositoryRoot 'mvnw.cmd') -B -f $pomPath "-Dtest=$unitTests" "-Dit.test=$integrationTests" "-Dtest.postgres.image=$PostgresImage" verify
    $verificationExitCode = $LASTEXITCODE
} finally {
    Pop-Location
}
exit $verificationExitCode
