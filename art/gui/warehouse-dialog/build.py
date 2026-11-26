from pathlib import Path
import subprocess,sys
base=Path(__file__).resolve().parent
server=Path('C:/Users/32633/Desktop/leaf')
jars=[server/'plugins/Rafter-dialog.jar']+list((server/'cache/taboolib/com.hiusers.rafter').glob('*.jar'))
jars+=list((server/'libraries').rglob('*.jar'))
# Put the relocated Kotlin 2.1 runtime before unrelocated libraries.
jars.sort(key=lambda p: 0 if '2.1.0_r2_258464374' in p.name else 1)
cp=';'.join(map(str,jars))
arg=base/'java.args'
if '--compile' in sys.argv:
 arg.write_text('-encoding\nUTF-8\n-cp\n"'+cp.replace('\\','/')+'"\n"'+str(base/'OfflinePreview.java').replace('\\','/')+'"',encoding='utf-8')
 subprocess.run(['javac','@'+str(arg)],check=True)
arg.write_text('-Djava.awt.headless=true\n-cp\n"'+str(base).replace('\\','/')+';'+cp.replace('\\','/')+'"\nOfflinePreview\n"'+str(base/'project').replace('\\','/')+'"',encoding='utf-8')
subprocess.run(['java','@'+str(arg)],check=True)
