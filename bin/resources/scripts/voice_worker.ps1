$ProgressPreference = 'SilentlyContinue'
Add-Type -AssemblyName PresentationCore
Add-Type -AssemblyName WindowsBase
Add-Type -AssemblyName System.Speech
$script:synth = New-Object System.Speech.Synthesis.SpeechSynthesizer
$script:synth.Volume = 100
$script:synth.Rate = -1
foreach ($v in $script:synth.GetInstalledVoices()) {
    if ($v.Enabled -and $v.VoiceInfo.Culture.Name -like 'id*') {
        $script:synth.SelectVoice($v.VoiceInfo.Name)
        break
    }
}
function Invoke-PlayMp3([string]$path) {
    [Console]::Beep(784, 150)
    [Console]::Beep(1046, 220)
    $script:playOk = $false
    $script:playFinished = $false
    $script:activeFrame = New-Object System.Windows.Threading.DispatcherFrame
    $script:activePlayer = New-Object System.Windows.Media.MediaPlayer
    $script:activePlayer.Volume = 1.0
    $script:activePlayer.add_MediaOpened({
        if ($script:activePlayer -ne $null) { $script:activePlayer.Play() }
    })
    $script:activePlayer.add_MediaEnded({
        $script:playOk = $true
        $script:playFinished = $true
        if ($script:activeFrame -ne $null) { $script:activeFrame.Continue = $false }
    })
    $script:activePlayer.add_MediaFailed({
        $script:playOk = $false
        $script:playFinished = $true
        if ($script:activeFrame -ne $null) { $script:activeFrame.Continue = $false }
    })
    $timer = New-Object System.Windows.Threading.DispatcherTimer
    $timer.Interval = [TimeSpan]::FromSeconds(18)
    $timer.add_Tick({
        param($s, $e)
        $s.Stop()
        $script:playFinished = $true
        if ($script:activeFrame -ne $null) { $script:activeFrame.Continue = $false }
    })
    try {
        $timer.Start()
        $script:activePlayer.Open([uri]::new($path))
        if (-not $script:playFinished) {
            [System.Windows.Threading.Dispatcher]::PushFrame($script:activeFrame)
        }
    } finally {
        $timer.Stop()
        if ($script:activePlayer -ne $null) {
            $script:activePlayer.Stop()
            $script:activePlayer.Close()
            $script:activePlayer = $null
        }
        $script:activeFrame = $null
    }
}
[Console]::Out.WriteLine('READY')
[Console]::Out.Flush()
while ($null -ne ($line = [Console]::In.ReadLine())) {
    if ([string]::IsNullOrWhiteSpace($line)) { continue }
    $idx = $line.IndexOf('|')
    if ($idx -le 0) { continue }
    $cmd = $line.Substring(0, $idx)
    $payload = [System.Text.Encoding]::UTF8.GetString([Convert]::FromBase64String($line.Substring($idx + 1)))
    if ($cmd -eq 'PLAY') {
        try {
            Invoke-PlayMp3 $payload | Out-Null
            [Console]::Out.WriteLine($(if ($script:playOk) { 'OK' } else { 'ERR' }))
        } catch {
            [Console]::Out.WriteLine('ERR')
        }
        [Console]::Out.Flush()
    } elseif ($cmd -eq 'SPEAK') {
        try {
            [Console]::Beep(784, 150)
            [Console]::Beep(1046, 220)
            $script:synth.Speak($payload)
            [Console]::Out.WriteLine('OK')
        } catch {
            [Console]::Out.WriteLine('ERR')
        }
        [Console]::Out.Flush()
    }
}