$ErrorActionPreference = "Stop"

$proj = "C:\Users\John\Desktop\Testing\SAIF_Fast_Launcher"
$tools = "C:\Users\John\Desktop\Testing\apk_builder_v3.0\tools\android-13"
$aapt2 = "$tools\aapt2.exe"
$androidJar = "$tools\android.jar"
$d8Jar = "$tools\lib\d8.jar"
$apkSignerJar = "$tools\lib\apksigner.jar"
$zipAlign = "$tools\zipalign.exe"

$build = "$proj\build"
if (Test-Path $build) { Remove-Item $build -Recurse -Force }
New-Item -ItemType Directory -Force -Path "$build\compiled_res", "$build\gen", "$build\classes", "$build\dex" | Out-Null

Write-Host "[1/6] Compiling resources..."
& $aapt2 compile --dir "$proj\res" -o "$build\compiled_res\res.zip"
if ($LASTEXITCODE -ne 0) { throw "aapt2 compile failed" }

Write-Host "[2/6] Linking resources..."
& $aapt2 link `
    -I $androidJar `
    --manifest "$proj\AndroidManifest.xml" `
    --java "$build\gen" `
    --auto-add-overlay `
    -o "$build\unsigned.apk" `
    "$build\compiled_res\res.zip"
if ($LASTEXITCODE -ne 0) { throw "aapt2 link failed" }

Write-Host "[3/6] Compiling Java sources (--release 8)..."
$javaFiles = @(
    Get-ChildItem -Path "$build\gen" -Recurse -Filter "*.java" | ForEach-Object { $_.FullName }
    Get-ChildItem -Path "$proj\src" -Recurse -Filter "*.java" | ForEach-Object { $_.FullName }
)
& javac --release 8 -cp $androidJar -d "$build\classes" @javaFiles
if ($LASTEXITCODE -ne 0) { throw "javac failed" }

Write-Host "[4/6] Dexing with d8..."
& "C:\Users\John\Desktop\SD.Next\venv\Scripts\python.exe" "$proj\strip_method_params.py" "$build\classes"
$classFiles = Get-ChildItem -Path "$build\classes" -Recurse -Filter "*.class" | ForEach-Object { $_.FullName }
& java -Xmx1024M -cp $d8Jar com.android.tools.r8.D8 --min-api 24 --lib $androidJar --output "$build\dex" @classFiles
if ($LASTEXITCODE -ne 0) { throw "d8 failed" }

Write-Host "[5/6] Packaging classes.dex into APK..."
Push-Location "$build\dex"
& jar.exe uf "$build\unsigned.apk" classes.dex
$jarExit = $LASTEXITCODE
Pop-Location
if ($jarExit -ne 0) { throw "jar uf failed" }

Write-Host "[6/6] Aligning & signing APK..."
& $zipAlign -f -p 4 "$build\unsigned.apk" "$build\aligned.apk"
if ($LASTEXITCODE -ne 0) { throw "zipalign failed" }

$ks = "$proj\saif_fast.jks"
if (-not (Test-Path $ks)) {
    & keytool -genkeypair -v -keystore $ks -storepass saif1234 -keypass saif1234 -alias saifkey -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=SAIF, OU=Mobile, O=SAIF, L=PK, S=KP, C=PK"
    if ($LASTEXITCODE -ne 0) { throw "keytool failed" }
}

$finalApk = "$proj\SAIF_Fast_Launcher.apk"
if (Test-Path $finalApk) { Remove-Item -Force $finalApk }
& java -cp $apkSignerJar com.android.apksigner.ApkSignerTool sign --ks $ks --ks-key-alias saifkey --ks-pass pass:saif1234 --key-pass pass:saif1234 --out $finalApk "$build\aligned.apk"
if ($LASTEXITCODE -ne 0) { throw "apksigner failed" }

$sizeKb = [Math]::Round((Get-Item $finalApk).Length / 1KB, 1)
Write-Host "SUCCESS! Built $finalApk ($sizeKb KB)"

adb start-server | Out-Null
$devs = adb devices | Select-String "075471522C011466"
if ($devs) {
    Write-Host "Installing on Tecno Pop 5 (075471522C011466)..."
    adb -s 075471522C011466 install -r -g "$finalApk"
    adb -s 075471522C011466 shell am force-stop com.saif.fastlauncher
    adb -s 075471522C011466 shell am start -n com.saif.fastlauncher/.MainActivity
} else {
    Write-Host "Tecno Pop 5 not connected right now — APK is built and ready at $finalApk"
}
