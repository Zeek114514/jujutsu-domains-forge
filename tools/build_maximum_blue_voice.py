"""Prepare charge / release assets from a locally separated user-supplied voice stem.

The stem is an input, not a claim that source separation removed every sound effect.
Does not register a sound event or change ordinary Blue gameplay.
"""
import argparse
import array
import hashlib
import json
import subprocess
from pathlib import Path


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--ffmpeg', required=True)
    parser.add_argument('--stem', type=Path, required=True)
    args = parser.parse_args()
    root = Path(__file__).resolve().parents[1]
    source = root / 'requested_limitless/maximum-output-blue-voicy.mp3'
    dest = root / 'requested_limitless/maximum-blue-prepared'
    preview = root / 'docs/images/maximum-blue-voice-preview.mp3'
    dest.mkdir(parents=True, exist_ok=True)
    preview.parent.mkdir(parents=True, exist_ok=True)
    # Keep the beginning intact: ASR's first-word timestamps differ across runs.
    filters = ('highpass=f=70,lowpass=f=9000,afftdn=nr=6:nf=-40,'
               'loudnorm=I=-18:TP=-2:LRA=11,aresample=44100,'
               'afade=t=in:st=0:d=0.008,afade=t=out:st=4.5:d=0.15')
    wav = dest / 'maximum_blue_charge.wav'
    def run(options):
        return subprocess.run([args.ffmpeg, '-y', '-v', 'error', *options],
                              check=True, capture_output=True).stdout
    run(['-i', str(args.stem), '-t', '4.65', '-af', filters,
         '-ac', '1', '-c:a', 'pcm_s16le', str(wav)])
    ogg = dest / 'maximum_blue_charge.ogg'
    run(['-i', str(wav), '-c:a', 'libvorbis', '-q:a', '6', str(ogg)])
    run(['-i', str(wav), '-c:a', 'libmp3lame', '-b:a', '192k', str(preview)])
    full = dest / 'full-separated-comparison.mp3'
    run(['-i', str(args.stem), '-ac', '1', '-af',
         'highpass=f=70,lowpass=f=9000,loudnorm=I=-18:TP=-2:LRA=11,aresample=44100,alimiter=limit=0.65:level=false',
         '-c:a', 'libmp3lame', '-b:a', '192k', str(full)])
    # User confirmed the 9.4-11.6s candidate as the desired Ao shout.
    release_wav = dest / 'maximum_blue_release.wav'
    release_ogg = dest / 'maximum_blue_release.ogg'
    shout = root / 'docs/images/maximum-blue-release-voice.mp3'
    release_filters = ('highpass=f=150,lowpass=f=5500,afftdn=nr=14:nf=-32:tn=1,'
                       'loudnorm=I=-18:TP=-4:LRA=11,aresample=44100,'
                       'alimiter=limit=0.65:level=false,afade=t=in:st=0:d=0.025,'
                       'afade=t=out:st=2:d=0.2')
    run(['-ss', '9.4', '-i', str(args.stem), '-t', '2.2', '-ac', '1',
         '-af', release_filters,
         '-c:a', 'pcm_s16le', str(release_wav)])
    run(['-i', str(release_wav), '-c:a', 'libmp3lame', '-b:a', '192k', str(shout)])
    run(['-i', str(release_wav), '-c:a', 'libvorbis', '-q:a', '6', str(release_ogg)])
    outputs = []
    for path in [wav, ogg, preview, full, shout, release_wav, release_ogg]:
        decoded = run(['-i', str(path), '-ar', '44100', '-ac', '1', '-f', 'f32le', '-'])
        samples = array.array('f')
        samples.frombytes(decoded)
        peak = max(map(abs, samples))
        assert peak < 1.0, (path, peak)
        duration = len(samples) / 44100
        minimum, maximum = (18.8, 19.0) if path == full else (2.1, 2.3) if path in [shout, release_wav, release_ogg] else (4.5, 4.8)
        assert minimum <= duration <= maximum, (path, duration)
        outputs.append({'file': path.relative_to(root).as_posix(),
                        'duration_seconds': duration, 'decoded_peak': peak,
                        'sha256': hashlib.sha256(path.read_bytes()).hexdigest()})
    manifest = {
        'source_page': 'https://www.voicy.network/sounds/s4VVnxzzFkm3PrBfhGk3Ig-maximum-output-blue',
        'source_file': source.relative_to(root).as_posix(),
        'source_sha256': hashlib.sha256(source.read_bytes()).hexdigest(),
        'stem_sha256': hashlib.sha256(args.stem.read_bytes()).hexdigest(),
        'separation_model': 'Kim_Vocal_2.onnx',
        'model_uvr_tail_md5': '970b3f9492014d18fefeedfe4773cb42',
        'separation': 'MDX stereo 44100Hz; polarity ensemble; compensation 1.009',
        'charge_source_interval_seconds': [0, 4.65],
        'processing_filters': filters,
        'release_processing_filters': release_filters,
        'full_comparison_peak_limiter': 0.65,
        'manual_listening_verified': False,
        'release_ao_clip_verified': 'User confirmed candidate in this conversation; ASR remains inconsistent.',
        'last_shout_candidate_source_interval_seconds': [9.4, 11.6],
        'last_shout_candidate_note': 'User confirmed Ao. Stronger adaptive spectral denoising applied to selected interval.',
        'gameplay_integrated': True,
        'limitations': 'Extracted vocals may retain effects. Release identity confirmed by user rather than ASR. Full comparison includes residual audio.',
        'outputs': outputs,
    }
    (dest / 'manifest.json').write_text(json.dumps(manifest, indent=2) + '\n', encoding='utf-8')
    print(json.dumps(outputs, indent=2))


if __name__ == '__main__':
    main()
