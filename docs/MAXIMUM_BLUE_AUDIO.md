# 最大功率苍：分段原声

原音是用户提供的 Voicy「Maximum Output Blue」录音。使用 Kim Vocal 2 的 MDX 人声分离与正负输入集成，再做轻量滤波、降噪、响度归一和淡入淡出。

- 试听：`docs/images/maximum-blue-voice-preview.mp3`。
- 已接入的蓄力语音：`maximum_blue_charge.ogg`，原音0–4.65秒，单声道44.1 kHz。
- 喊“苍”：用户试听并确认的原音9.4–11.6秒，追加自适应降噪，输出 `maximum_blue_release.ogg`；试听 `docs/images/maximum-blue-release-voice.mp3`。
- 原始录音和完整分离对照均为本地制备文件。
- 输入、处理参数、输出时长与哈希见[音频清单](../requested_limitless/maximum-blue-prepared/manifest.json)。

自动识别能定位前半段“术式顺转・出力最大”；短促喊声识别不一致，其身份依据用户试听确认。人声分离可能留有气流残响；自动识别和峰值检查不等于实际听感验收。

1.15.0接入两段语音：持续按住约0.4秒后开始蓄力句，约5.1秒完成蓄力，核心开始操控时喊“苍”。普通苍仍使用原来的语音，提前松开则停止最大出力句。玩法和验证见 `MAXIMUM_BLUE_1_15.md`。

重新生成：

```powershell
python tools/build_maximum_blue_voice.py --ffmpeg <ffmpeg.exe> --stem build/max-blue-audio/vocals-denoised.wav
```

分离中间件、模型和 Python 依赖位于忽略的 `build/max-blue-audio`，不随项目打包。脚本要求先提供分离后的 WAV；不会自动下载模型。

原始角色录音及其派生文件不属于本项目代码的 MIT 许可。
