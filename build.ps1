param([string]$Toolchain,[string[]]$Tasks=@(':phone:clean',':watch:clean','testReleaseUnitTest','assembleRelease','lintRelease'))
$ErrorActionPreference='Stop'
$PSNativeCommandUseErrorActionPreference=$true
Set-Location $PSScriptRoot
if ($Toolchain) {
    $env:JAVA_HOME=Join-Path $Toolchain 'jdk-17'
    $env:ANDROID_HOME=Join-Path $Toolchain 'android-sdk'
}
if (!$env:JAVA_HOME -or !(Test-Path (Join-Path $env:JAVA_HOME 'bin/java.exe'))) {
    throw 'Set JAVA_HOME to your JDK 17 directory.'
}
if (!$env:ANDROID_HOME -or !(Test-Path (Join-Path $env:ANDROID_HOME 'platforms/android-35/android.jar')) -or
    !(Test-Path (Join-Path $env:ANDROID_HOME 'build-tools/35.0.0/apksigner.bat'))) {
    throw 'Set ANDROID_HOME to the SDK with Android Platform 35 and Build Tools 35.0.0 installed.'
}
$env:Path="$env:JAVA_HOME\bin;$env:Path"
$env:GRADLE_USER_HOME="$PWD\build\trail-tools\cache"
$env:ANDROID_USER_HOME="$PWD\build\trail-tools\android"
New-Item -ItemType Directory -Force private,build/trail-tools | Out-Null
$gradle='build/trail-tools/gradle-8.11.1/bin/gradle.bat'
if (!(Test-Path $gradle)) {
    $zip='build/trail-tools/gradle-8.11.1-bin.zip'
    Invoke-WebRequest 'https://downloads.gradle.org/distributions/gradle-8.11.1-bin.zip' -OutFile $zip
    if ((Get-FileHash $zip).Hash -ne 'f397b287023acdba1e9f6fc5ea72d22dd63669d59ed4a289a29b1a76eee151c6') {throw 'Gradle checksum mismatch'}
    [IO.Compression.ZipFile]::ExtractToDirectory((Resolve-Path $zip).Path,(Resolve-Path 'build/trail-tools').Path)
}
if (!(Test-Path private/trail.jks)) {
    if (!(Test-Path private/trail.password)) {
        [Convert]::ToBase64String([Security.Cryptography.RandomNumberGenerator]::GetBytes(32)) |
            Set-Content -LiteralPath private/trail.password -NoNewline -Encoding ascii
    }
    keytool -genkeypair -keystore private/trail.jks -alias trail -keyalg RSA -keysize 3072 -validity 10000 -dname CN=Tropa -storepass:file private/trail.password -keypass:file private/trail.password
}
& $gradle --console=plain -p . @Tasks
if ($Tasks -contains 'assembleRelease') {
    foreach ($module in @('phone','watch')) {
        $apk="build/Tropa-$module.apk"
        Copy-Item "$module/build/outputs/apk/release/$module-release.apk" $apk
        & "$env:ANDROID_HOME\build-tools\35.0.0\apksigner.bat" verify $apk
        Get-Item $apk | Select-Object Name,Length
    }
}
