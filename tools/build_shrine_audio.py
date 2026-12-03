"""Short dry Shrine-only cuts, processed from existing requested slash recordings."""
from pathlib import Path
import argparse,subprocess,array,math,json,hashlib
parser=argparse.ArgumentParser();parser.add_argument('--ffmpeg',required=True);args=parser.parse_args()
root=Path(__file__).resolve().parents[1];dest=root/'src/main/resources/assets/unlimitedvoid/sounds';src=root/'requested_slashes'
def decode(name,high,rate=44100):
    raw=subprocess.run([args.ffmpeg,'-v','error','-i',str(src/name),'-af',f'asetrate={rate},aresample=44100,highpass=f={high},lowpass=f=9500','-ac','1','-ar','44100','-f','f32le','-'],check=True,capture_output=True).stdout
    a=array.array('f');a.frombytes(raw);return a
def transient(samples,length):
    peak=max(range(len(samples)),key=lambda i:abs(samples[i]));start=max(0,peak-220)
    return [samples[start+i] if start+i<len(samples) else 0 for i in range(int(length*44100))]
manifest=[]
for kind,count,duration in [('cut',4,.115),('hit',3,.18)]:
    for variant in range(count):
        primary=transient(decode('launched.mp3' if variant%2==0 else 'launched2.mp3',1050 if kind=='cut' else 280,44100+variant*750),duration)
        edge=transient(decode('landed.mp3',2600 if kind=='cut' else 550),duration)
        out=array.array('f');n=len(primary)
        for i in range(n):
            t=i/44100;attack=min(1,t/.0015);tail=min(1,(duration-t)/.018)
            out.append((primary[i]*(.8 if kind=='cut' else .35)+edge[i]*(.3 if kind=='cut' else .85))*attack*tail*math.exp(-t*(13 if kind=='cut' else 8)))
        peak=max(abs(x) for x in out);assert peak>1e-6
        gain=.72/peak;out=array.array('f',(x*gain for x in out));name=f'shrine_{kind}_{variant+1}.ogg';path=dest/name
        subprocess.run([args.ffmpeg,'-y','-v','error','-f','f32le','-ar','44100','-ac','1','-i','-','-c:a','libvorbis','-q:a','5',str(path)],input=out.tobytes(),check=True)
        decoded=subprocess.run([args.ffmpeg,'-v','error','-i',str(path),'-f','f32le','-ac','1','-ar','44100','-'],check=True,capture_output=True).stdout
        a=array.array('f');a.frombytes(decoded);peak=max(abs(x) for x in a);assert peak<.95
        manifest.append({'file':name,'duration':len(a)/44100,'decoded_peak':peak,'sha256':hashlib.sha256(path.read_bytes()).hexdigest()})
(root/'requested_slashes/shrine-processed-1.14.1.json').write_text(json.dumps({'source_files':['launched.mp3','launched2.mp3','landed.mp3'],'processing':'Strongest transient, high-pass, shortened envelope, four cut and three hit variants; no original vanilla audio.','outputs':manifest},indent=2)+'\n',encoding='utf-8')
print(json.dumps(manifest))
