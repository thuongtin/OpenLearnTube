import json,subprocess as sp,sys
from fractions import Fraction
def probe(*args):
 return json.loads(sp.check_output(['ffprobe','-v','error','-select_streams','a:0',*args,'-of','json',sys.argv[1]]))
s=probe('-show_entries','stream=sample_rate,time_base')['streams'][0]
frames=probe('-show_frames','-show_entries','frame=pts,nb_samples')['frames']
gaps=[(int(b['pts'])-int(a['pts']))*Fraction(s['time_base'])*int(s['sample_rate'])-int(a['nb_samples']) for a,b in zip(frames,frames[1:])]
print(json.dumps(dict(frames=len(frames),sample_rate=int(s['sample_rate']),samples=sum(int(a['nb_samples']) for a in frames),nonzero_steps=sum(x!=0 for x in gaps),max_abs_gap_samples=float(max(map(abs,gaps))),duration_correct=(sum(int(a['nb_samples']) for a in frames)==int(s['sample_rate'])*99))))
sys.exit(not (gaps and all(x==0 for x in gaps) and sum(int(a['nb_samples']) for a in frames)==99*int(s['sample_rate'])))
