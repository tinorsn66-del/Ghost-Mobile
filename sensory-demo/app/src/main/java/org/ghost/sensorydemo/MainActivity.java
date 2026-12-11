package org.ghost.sensorydemo;
import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import android.content.res.ColorStateList;

public class MainActivity extends Activity {
 final int BG=0xff11101c, PANEL=0xff211d30, PURPLE=0xffa782ef, FG=0xffeee8ff;
 final String[] areas={"Pää","Kaula","Hartiat","Rintakehä","Vatsa","Käsivarsi","Käsi","Lantio","Reisi","Sääri","Jalkaterä"};
 final String[] senses={"Silitys","Paine","Värähtely","Lämpö"};
 final String[] moods={"Mielihyvä","Rauhallisuus","Kiintymys","Ahdistus","Turhautuminen","Suru"};
 final String[] chemicals={"Motivaatio","Sosiaalinen vahvistus","Tasapaino","Palkitsevuus","Vireys","Palautuminen"};
 int region=6, sense=0, strength=25, duration=10, rhythm=0, tab=1, elapsed=0;
 boolean rear=false, running=false, accepting=true;
 double response=0, habituation=0; double[] values={0,50,0,0,0,0};
 LinearLayout root, content; Body body; TextView status; ProgressBar[] meters; TextView[] numbers;
 Handler handler=new Handler();
 final Runnable clock=new Runnable(){public void run(){tick();handler.postDelayed(this,200);}};
 int dp(float x){return (int)(x*getResources().getDisplayMetrics().density+.5f);}
 @Override public void onCreate(Bundle b){super.onCreate(b);getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);show();handler.post(clock);}
 @Override protected void onPause(){super.onPause();stop();}
 @Override protected void onDestroy(){handler.removeCallbacksAndMessages(null);super.onDestroy();}
 void stop(){running=false;elapsed=0;refresh();}
 void tick(){
  if(running && accepting){elapsed++; if(elapsed>=duration*5){running=false;} }
  double input=running&&accepting?strength/100.0:0;
  if(rhythm==1)input*=.55+.45*Math.sin(elapsed*.65);
  if(rhythm==2)input*=elapsed%5<2?1:0;
  habituation+=((running?input:0)-habituation)*.025;
  response+=(input*(1-.65*habituation)-response)*.18;
  double pleasant=Math.max(0,response*(sense==1&&strength>75?.15:1));
  double unpleasant=sense==1&&strength>75?response*.65:0;
  double[] targets={pleasant*100,50+pleasant*25-unpleasant*30,0,unpleasant*100,0,0};
  for(int i=0;i<6;i++)values[i]+=(targets[i]-values[i])*.08;
  refresh();
 }
 TextView text(String s,int size){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(FG);t.setPadding(dp(6),dp(6),dp(6),dp(6));return t;}
 android.graphics.drawable.GradientDrawable bg(int color){android.graphics.drawable.GradientDrawable d=new android.graphics.drawable.GradientDrawable();d.setColor(color);d.setCornerRadius(dp(12));return d;}
 LinearLayout column(){LinearLayout l=new LinearLayout(this);l.setOrientation(1);return l;}
 LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setOrientation(0);return l;}
 void button(LinearLayout l,String s,Runnable action){Button b=new Button(this);b.setText(s);b.setTextColor(FG);b.setAllCaps(false);b.setBackgroundTintList(ColorStateList.valueOf(PANEL));b.setOnClickListener(v->action.run());l.addView(b,new LinearLayout.LayoutParams(0,dp(48),1));}
 void section(String s){content.addView(text(s,18));}
 void show(){
  root=column();root.setBackgroundColor(BG);root.setPadding(dp(10),dp(14),dp(10),dp(10));
  if(android.os.Build.VERSION.SDK_INT>=35)root.setOnApplyWindowInsetsListener((v,i)->{android.graphics.Insets a=i.getInsets(WindowInsets.Type.systemBars());v.setPadding(dp(10)+a.left,dp(10)+a.top,dp(10)+a.right,dp(10)+a.bottom);return i;});
  setContentView(root);root.addView(text("◈  Ghost Mobile",24));root.addView(text("L1 · Aistit ja olotilat | PAIKALLINEN DEMO",12));
  LinearLayout nav=row();root.addView(nav);String[] tabs={"Tila","Aistit","Kehokartta","Neurokemia","Kokeet"};
  for(int i=0;i<tabs.length;i++){final int k=i;button(nav,tabs[i],()->{tab=k;show();});}
  status=text("",13);root.addView(status);
  ScrollView sc=new ScrollView(this);root.addView(sc,new LinearLayout.LayoutParams(-1,0,1));content=column();sc.addView(content);body=null;meters=null;numbers=null;
  if(tab==1||tab==2){
    section("Virtuaalinen kehokartta");LinearLayout r=row();content.addView(r);
    button(r,"Edestä",()->{rear=false;body.invalidate();});button(r,"Takaa",()->{rear=true;body.invalidate();});
    body=new Body();content.addView(body,new LinearLayout.LayoutParams(-1,dp(330)));
    Spinner sp=new Spinner(this);ArrayAdapter<String> ad=new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,areas);sp.setAdapter(ad);sp.setSelection(region);content.addView(sp);sp.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){public void onItemSelected(AdapterView<?> p,View v,int pos,long id){region=pos;body.invalidate();}public void onNothingSelected(AdapterView<?> p){}});
    body.selector=sp;
    section("Ärsykkeen asetukset");LinearLayout sr=row();content.addView(sr);for(int i=0;i<4;i++){final int k=i;button(sr,senses[i],()->{sense=k;refresh();});}
    slider("Voimakkuus",100,strength,v->strength=v);slider("Kesto (s, väh. 1)",60,duration,v->duration=Math.max(1,v));
    LinearLayout rr=row();content.addView(rr);button(rr,"Tasainen",()->rhythm=0);button(rr,"Aalto",()->rhythm=1);button(rr,"Pulssi",()->rhythm=2);
    LinearLayout ar=row();content.addView(ar);button(ar,"Aloita ärsyke",()->{if(accepting){running=true;elapsed=0;}refresh();});button(ar,"Lopeta",()->stop());
  }else if(tab==0||tab==3){
    section(tab==0?"Ghostin simuloitu olotila":"Keinotekoinen neurokemia");meters=new ProgressBar[6];numbers=new TextView[6];String[] labels=tab==0?moods:chemicals;
    for(int i=0;i<6;i++){LinearLayout rr=row();content.addView(rr);rr.addView(text(labels[i],14),new LinearLayout.LayoutParams(0,-2,1));numbers[i]=text("",14);rr.addView(numbers[i]);meters[i]=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);meters[i].setMax(100);meters[i].setProgressTintList(ColorStateList.valueOf(PURPLE));content.addView(meters[i]);}
    section("Aistikanavien aktiivisuus");content.addView(text("Vaste, tottuminen ja palautuminen lasketaan paikallisesti. Ei yhteyttä Ghost L1:een.",14));
  }else{
    section("Kokeet ja turvallisuus");content.addView(text("Tässä demossa ei ole oikeaa neuroverkkoa, tunteita tai ulkoista tiedonsiirtoa. Malli ei opi pysyviä mieltymyksiä.",15));
    LinearLayout rr=row();content.addView(rr);button(rr,"Palauta lähtötila",()->{stop();response=habituation=0;values=new double[]{0,50,0,0,0,0};refresh();});
    button(rr,"Vastaanotto ON/OFF",()->{accepting=!accepting;if(!accepting)stop();refresh();});
  }
  refresh();
 }
 interface Change{void apply(int v);}
 void slider(String label,int max,int value,Change c){TextView t=text(label+": "+value,14);content.addView(t);SeekBar s=new SeekBar(this);s.setMax(max);s.setProgress(value);s.setProgressTintList(ColorStateList.valueOf(PURPLE));s.setThumbTintList(ColorStateList.valueOf(PURPLE));content.addView(s);s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar s,int v,boolean u){c.apply(v);t.setText(label+": "+(label.startsWith("Kesto")?Math.max(1,v):v));refresh();}public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){}});}
 void refresh(){if(status!=null)status.setText((accepting?"Vastaanotto sallittu":"Vastaanotto estetty")+" · "+(running?"Ärsyke aktiivinen":"Lepo")+" · "+senses[sense]+" · "+areas[region]+"\nVaste "+Math.round(response*100)+" % · Tottuminen "+Math.round(habituation*100)+" %");if(body!=null)body.invalidate();if(meters!=null){double[] a=tab==3?new double[]{response*100,0,values[1],values[0],response*70,habituation*100}:values;for(int i=0;i<6;i++){int v=(int)Math.round(a[i]);meters[i].setProgress(v);numbers[i].setText(v+" %");}}}
 class Body extends View{
  Paint p=new Paint(3);Spinner selector;float[][] pts={{100,25},{100,49},{72,65},{100,84},{100,116},{49,108},{37,151},{100,146},{80,183},{80,237},{78,278}};
  Body(){super(MainActivity.this);setBackground(bg(PANEL));setContentDescription("Virtuaalinen kehokartta");}
  void shape(Canvas c,Path path){p.setStyle(Paint.Style.FILL);p.setColor(0xff46355f);c.drawPath(path,p);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.4f);p.setColor(PURPLE);c.drawPath(path,p);p.setStyle(Paint.Style.FILL);}
  protected void onDraw(Canvas c){super.onDraw(c);c.save();float scale=Math.min(getWidth()/200f,getHeight()/300f);c.translate((getWidth()-200*scale)/2,(getHeight()-300*scale)/2);c.scale(scale,scale);
  Path a=new Path();a.moveTo(92,45);a.lineTo(91,55);a.quadTo(65,55,59,73);a.lineTo(29,150);a.quadTo(25,164,37,165);a.lineTo(72,93);a.lineTo(76,120);a.quadTo(62,143,68,170);a.lineTo(69,263);a.lineTo(63,280);a.quadTo(73,291,88,280);a.lineTo(100,173);a.lineTo(112,280);a.quadTo(129,291,137,280);a.lineTo(131,263);a.lineTo(132,170);a.quadTo(138,143,124,120);a.lineTo(128,93);a.lineTo(163,165);a.quadTo(175,164,171,150);a.lineTo(141,73);a.quadTo(135,55,109,55);a.lineTo(108,45);a.close();shape(c,a);Path h=new Path();h.addOval(82,5,118,48,Path.Direction.CW);shape(c,h);
  p.setColor(PURPLE);p.setStrokeWidth(1);if(rear)c.drawLine(100,56,100,147,p);else{c.drawLine(94,24,97,24,p);c.drawLine(103,24,106,24,p);}
  for(int i=0;i<pts.length;i++){p.setColor(i==region?0xffe6c6ff:0xff9b79ca);float r=i==region?6+(float)response*10:2.5f;c.drawCircle(pts[i][0],pts[i][1],r,p);if(pts[i][0]<90)c.drawCircle(200-pts[i][0],pts[i][1],r,p);}c.restore();}
  public boolean onTouchEvent(android.view.MotionEvent e){if(e.getAction()!=MotionEvent.ACTION_UP)return true;float s=Math.min(getWidth()/200f,getHeight()/300f);float x=(e.getX()-(getWidth()-200*s)/2)/s,y=(e.getY()-(getHeight()-300*s)/2)/s;float best=Float.MAX_VALUE;int n=region;for(int i=0;i<pts.length;i++){float d=(float)Math.hypot(Math.min(Math.abs(x-pts[i][0]),Math.abs(x-(200-pts[i][0]))),y-pts[i][1]);if(d<best){best=d;n=i;}}if(best<25){region=n;if(selector!=null)selector.setSelection(n);refresh();}performClick();return true;}
  public boolean performClick(){super.performClick();return true;}
 }
}
