"""Original transient crack and descending bass impact; no sampled character audio."""
from pathlib import Path
import argparse, array, math, random, subprocess
p=argparse.ArgumentParser();p.add_argument('--ffmpeg',required=True);args=p.parse_args()
rate=44100;rng=random.Random(1160);samples=array.array('f')
for i in range(int(rate*.55)):
    t=i/rate
    bass=math.sin(2*math.pi*(68*t-26*t*t))*math.exp(-t*12)
    crack=rng.uniform(-1,1)*(math.exp(-t*130)+.35*math.exp(-abs(t-.028)*240)+.2*math.exp(-abs(t-.055)*240))
    samples.append((.62*bass+.65*crack)*min(1,t/.001))
gain=.75/max(map(abs,samples));samples=array.array('f',(x*gain for x in samples))
dest=Path(__file__).resolve().parents[1]/'src/main/resources/assets/unlimitedvoid/sounds/black_flash.ogg'
subprocess.run([args.ffmpeg,'-y','-v','error','-f','f32le','-ar',str(rate),'-ac','1','-i','-','-c:a','libvorbis','-q:a','6',str(dest)],input=samples.tobytes(),check=True)
