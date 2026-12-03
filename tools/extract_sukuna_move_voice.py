"""MDX vocal isolation for the user-requested Japanese line. Never synthesizes speech."""
from pathlib import Path
import argparse,sys,subprocess,json,hashlib

def main():
    parser=argparse.ArgumentParser();parser.add_argument('--source',type=Path,required=True);parser.add_argument('--output',type=Path,required=True);parser.add_argument('--seconds',type=float,default=5.5)
    parser.add_argument('--ffmpeg',default='ffmpeg')
    args=parser.parse_args();project=Path(__file__).resolve().parents[1];models=project/'build/max-blue-audio';args.output.mkdir(parents=True,exist_ok=True)
    sys.path.insert(0,str(models/'python-deps'))
    import numpy as np
    from scipy.fft import rfft,irfft
    import onnxruntime as ort
    import soundfile as sf
    ff=args.ffmpeg
    raw=subprocess.run([ff,'-v','error','-i',str(args.source),'-t',str(args.seconds),'-f','f32le','-ar','44100','-ac','2','-'],check=True,capture_output=True).stdout
    mix=np.frombuffer(raw,dtype=np.float32).reshape(-1,2).T.copy()
    fft=7680;hop=1024;bins=3072;frames=256;size=hop*(frames-1);trim=fft//2;generate=size-2*trim
    window=(.5-.5*np.cos(2*np.pi*np.arange(fft)/fft)).astype(np.float32)
    def stft(x):
        x=np.pad(x,((0,0),(trim,trim)),mode='reflect');blocks=np.lib.stride_tricks.sliding_window_view(x,fft,axis=-1)[:,::hop,:]
        z=rfft(blocks*window,axis=-1).transpose(0,2,1)
        return np.stack((z.real,z.imag),axis=1).reshape(1,4,fft//2+1,frames).astype(np.float32)
    def istft(s):
        z=s.reshape(2,2,-1,frames);z=z[:,0]+1j*z[:,1];z=np.pad(z,((0,0),(0,fft//2+1-z.shape[1]),(0,0)))
        blocks=irfft(z.transpose(0,2,1),n=fft,axis=-1)*window
        out=np.zeros((2,size+fft),np.float32);weight=np.zeros(size+fft,np.float32)
        for i in range(frames):out[:,i*hop:i*hop+fft]+=blocks[:,i];weight[i*hop:i*hop+fft]+=window*window
        return (out/np.maximum(weight,1e-8))[:,trim:trim+size]
    check=np.pad(mix[:,:size],((0,0),(0,max(0,size-mix.shape[1]))));error=float(np.max(np.abs(istft(stft(check))-check)));assert error<1e-5
    options=ort.SessionOptions();options.intra_op_num_threads=4;options.inter_op_num_threads=1
    model=ort.InferenceSession(str(models/'Kim_Vocal_2.onnx'),sess_options=options,providers=['CPUExecutionProvider'])
    padded=np.pad(mix,((0,0),(trim,size)),mode='constant');parts=[]
    for offset in range(0,mix.shape[1],generate):
        segment=padded[:,offset:offset+size];s=stft(segment)[:,:,:bins,:];s[:,:,:3,:]=0
        prediction=(model.run(None,{'input':s})[0]-model.run(None,{'input':-s})[0])*.5
        parts.append(istft(prediction)[:,trim:-trim]*1.009);print('Vocal separation',offset,flush=True)
    voice=np.concatenate(parts,axis=1)[:,:mix.shape[1]]
    sf.write(args.output/'vocals-full.wav',voice.T,44100,subtype='FLOAT');sf.write(args.output/'removed-background.wav',(mix-voice).T,44100,subtype='FLOAT')
    manifest={'source':str(args.source),'source_page':'https://www.youtube.com/watch?v=Ojv7QUBQIrs','source_sha256':hashlib.sha256(args.source.read_bytes()).hexdigest(),'model':'Kim_Vocal_2.onnx','processing':'MDX stereo polarity ensemble, compensation 1.009','source_interval':[0,args.seconds],'stft_roundtrip_max_error':error,'manual_listening_verified':False,'limitations':'Separation can retain residual effects; not synthesized voice.'}
    (args.output/'separation.json').write_text(json.dumps(manifest,indent=2),encoding='utf8')
    subprocess.run([ff,'-y','-v','error','-i',str(args.output/'vocals-full.wav'),'-ar','16000','-ac','1',str(args.output/'vocals-asr.wav')],check=True)

if __name__=='__main__':main()
