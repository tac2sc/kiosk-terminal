package local.kiosktmux;
import me.jxl.kiosk.plugins.*;
import java.util.*;
import java.util.concurrent.*;
import com.jcraft.jsch.*;
import android.graphics.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

public final class Plugin implements KioskPlugin {
 File trustDir;
 volatile Map<String,Object> settings=Collections.emptyMap();
 final Set<Terminal> cards=Collections.newSetFromMap(new ConcurrentHashMap<Terminal,Boolean>());
 public void start(PluginHost h,Map<String,Object> s){trustDir=new File(h.dataDirectory());configure(s);h.publishCardRenderer("terminal",(surface,args)->{Terminal t=new Terminal(surface,args);cards.add(t);return t;});}
 public void configure(Map<String,Object> s){settings=new HashMap<>(s);}
 public void execute(String c,Map<String,Object> a){} public void onEvent(String e,Map<String,Object> p){}
 public void stop(){for(Terminal t:cards)t.onDestroy();cards.clear();}
 static String str(Map<String,Object> m,String k){Object o=m.get(k);return o==null?"":String.valueOf(o);}
 static int num(Map<String,Object> m,String k,int d){Object o=m.get(k);try{return o instanceof Number?((Number)o).intValue():Integer.parseInt(String.valueOf(o));}catch(Exception e){return d;}}
 static boolean flag(Map<String,Object> m,String k){return "true".equalsIgnoreCase(str(m,k))||"1".equals(str(m,k));}
 final class Terminal implements CardRenderer {
 final CardSurface surface; final ScheduledExecutorService worker=Executors.newSingleThreadScheduledExecutor();
 volatile Map<String,Object> args; volatile long visible; volatile boolean dead; volatile Session session; volatile String output="Configure SSH server in plugin settings",header="Kiosk Tmux"; volatile int cycle; Map<String,Object> last; int lastServer; boolean blocked; long next; String drawn=""; int dw,dh; float tx,ty,panX,panY; long touchStart; boolean menu; String overrideMode=""; boolean toggleStatus;
 Terminal(CardSurface s,Map<String,Object> a){surface=s;args=new HashMap<>(a);worker.scheduleWithFixedDelay(this::poll,0,250,TimeUnit.MILLISECONDS);}
 public void onArgs(CardSurface s,Map<String,Object> a){if(!args.equals(a)){overrideMode="";toggleStatus=false;}args=new HashMap<>(a);s.requestFrame();}
 public void onTouch(CardSurface s,int action,float x,float y){if(action==CardSurface.TOUCH_DOWN){tx=x;ty=y;touchStart=System.nanoTime();}else if(action==CardSurface.TOUCH_UP){float dx=x-tx,dy=y-ty;float threshold=0.12f*s.width();if(menu){if(y<s.height()/2f){overrideMode=x<s.width()/3f?"fit":x<2*s.width()/3f?"fill":"zoom";}else toggleStatus=!toggleStatus;menu=false;}else if(System.nanoTime()-touchStart>600000000L&&Math.abs(dx)<threshold&&Math.abs(dy)<threshold){menu=true;}else if(mode().equals("zoom")&&(Math.abs(dx)>threshold||Math.abs(dy)>threshold)){panX=Math.max(0,Math.min(1,panX-dx/s.width()));panY=Math.max(0,Math.min(1,panY-dy/s.height()));}else if(Math.abs(dx)>threshold){cycle+=dx<0?1:-1;}else if(Math.abs(dy)<threshold){cycle++;}s.requestFrame();}}
 void close(){Session old=session;session=null;if(old!=null)old.disconnect();}
 public void onDestroy(){dead=true;worker.shutdownNow();close();cards.remove(this);}
 void poll(){if(dead)return;long now=System.nanoTime()/1000000;if(now-visible>1500){close();return;}if(now<next && last==settings)return;Map<String,Object> a=args,m=settings;int n=num(a,"server",1);next=now+Math.max(500,num(a,"interval",500));try{
 if(last!=m||lastServer!=n){close();blocked=false;last=m;lastServer=n;}
 if(blocked)return; String host=str(m,"host"+n),user=str(m,"user"+n);if(host.isEmpty()||user.isEmpty())throw new IOException("Set host and user");
 if(session==null||!session.isConnected()){JSch j=new JSch();j.setHostKeyRepository(new HostKeyRepository(){public int check(String h,byte[] key){try{return Trust.check(trustDir,host.toLowerCase(Locale.ROOT)+":"+num(m,"port"+n,22),key)?OK:CHANGED;}catch(Exception e){return CHANGED;}}public void add(HostKey k,UserInfo u){}public void remove(String h,String t){}public void remove(String h,String t,byte[] k){}public String getKnownHostsRepositoryID(){return "TOFU";}public HostKey[] getHostKey(){return new HostKey[0];}public HostKey[] getHostKey(String h,String t){return new HostKey[0];}});
 Session ss=j.getSession(user,host,num(m,"port"+n,22));ss.setConfig("StrictHostKeyChecking","yes");ss.setConfig("PreferredAuthentications","password,keyboard-interactive");ss.setPassword(str(m,"password"+n));ss.setTimeout(5000);session=ss;ss.connect(5000);if(dead){close();return;}}
 String pane=str(a,"pane");String list=run("tmux list-panes -a -F '#{pane_id} #{session_name}:#{window_index}.#{pane_index}'");ArrayList<String> lines=new ArrayList<>();for(String l:list.split("\n"))if(l.matches("%[0-9]+ .*"))lines.add(l);if(lines.isEmpty())throw new IOException("No tmux panes");String label=pane;if(pane.isEmpty()){label=lines.get(Math.floorMod(cycle,lines.size()));pane=label.split(" ",2)[0];}if(!pane.matches("%[0-9]+"))throw new IOException("Pane must be %number");String snapshot=run("tmux capture-pane -p -e -t "+pane);header=host+" | "+label;output=snapshot;
 }catch(Exception e){close();header="Disconnected";blocked=e instanceof JSchChangedHostKeyException;output=blocked?"SSH host key changed or trust storage failed. Verify server key before clearing plugin data.":e.getClass().getSimpleName()+": "+String.valueOf(e.getMessage());next=now+3000;}}
 String run(String command)throws Exception{Session ss=session;if(ss==null)throw new IOException("Disconnected");ChannelExec ch=(ChannelExec)ss.openChannel("exec");try{ch.setCommand(command);ch.setInputStream(null);InputStream in=ch.getInputStream();ch.connect(4000);ByteArrayOutputStream b=new ByteArrayOutputStream();byte[] buf=new byte[8192];long end=System.nanoTime()+5000000000L;while(!dead&&System.nanoTime()<end){while(in.available()>0){int r=in.read(buf);if(r<0)break;b.write(buf,0,r);if(b.size()>524288)throw new IOException("Snapshot too large");}if(ch.isClosed()&&in.available()==0){if(ch.getExitStatus()!=0)throw new IOException("tmux command failed");return new String(b.toByteArray(),StandardCharsets.UTF_8);}Thread.sleep(15);}throw new IOException("SSH command timeout");}finally{ch.disconnect();}}
 float stretch(){int v=num(args,"vertical_stretch",0);return v==0?(mode().equals("fill")?0:100):Math.max(100,Math.min(150,v));}
 String mode(){String m=overrideMode.isEmpty()?str(args,"scale"):overrideMode;return m.equals("fit")||m.equals("zoom")?m:"fill";}
 public void onFrame(CardSurface s,long time){visible=System.nanoTime()/1000000;String text=output,h=header,key=h+"\n"+text+mode()+menu+toggleStatus+args+panX+panY;int w=s.width(),height=s.height();if(!key.equals(drawn)||w!=dw||height!=dh){Canvas c=s.lockCanvas();if(c!=null){try{Ansi.draw(c,w,height,h,text,mode(),(flag(args,"status")^toggleStatus)||h.equals("Disconnected")||h.equals("Kiosk Tmux"),panX,panY,stretch(),Math.max(50,Math.min(150,num(args,"horizontal_stretch",100))),Math.max(50,Math.min(150,num(args,"font_scale",100))),str(args,"vertical_alignment"),str(args,"font_weight"),flag(args,"diagnostic"));if(menu){Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);p.setColor(0xee202020);c.drawRect(0,0,w,height,p);p.setColor(Color.WHITE);p.setTextSize(Math.max(16,w/32f));p.setTextAlign(Paint.Align.CENTER);c.drawText("Fit",w/6f,height/4f,p);c.drawText("Fill",w/2f,height/4f,p);c.drawText("Zoom",w*5/6f,height/4f,p);c.drawText("Toggle status",w/2f,height*3/4f,p);}drawn=key;dw=w;dh=height;}finally{s.unlockCanvasAndPost(c);}}}s.requestFrame();}
 }
}
