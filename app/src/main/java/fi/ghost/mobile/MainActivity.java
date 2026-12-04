package fi.ghost.mobile;
import android.app.Activity;
import android.os.Bundle;
import android.graphics.Color;
import android.widget.*;
import android.view.*;
public class MainActivity extends Activity {
 LinearLayout root, body; String draft=""; EditText input; String history="";
 int bg=0xff101119, fg=0xffeeeaf8, accent=0xffbca2ff;
 int dp(int n){return (int)(n*getResources().getDisplayMetrics().density);}
 TextView label(String s,int size){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(fg);t.setPadding(dp(8),dp(8),dp(8),dp(8));return t;}
 void button(LinearLayout p,String s,Runnable r){Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setOnClickListener(v->r.run());p.addView(b);}
 public void onCreate(Bundle b){super.onCreate(b);root=new LinearLayout(this);root.setOrientation(1);root.setBackgroundColor(bg);root.setPadding(dp(12),dp(32),dp(12),dp(24));setContentView(root);root.addView(label("Ghost Mobile 0.1 Alpha",24));root.addView(label("ESITTELYTILA • Ei yhteyttä Ghostiin",14));HorizontalScrollView hs=new HorizontalScrollView(this);LinearLayout nav=new LinearLayout(this);hs.addView(nav);root.addView(hs);for(String s:new String[]{"Chat","Toiminta","Kone","Asetukset"})button(nav,s,()->show(s));ScrollView sc=new ScrollView(this);body=new LinearLayout(this);body.setOrientation(1);sc.addView(body);root.addView(sc,new LinearLayout.LayoutParams(-1,0,1));show("Chat");}
 void show(String page){if(input!=null){draft=input.getText().toString();input=null;}body.removeAllViews();body.addView(label(page,22));switch(page){
 case "Chat": body.addView(label("Paikallinen käyttöliittymätesti. Viestejä ei lähetetä Ghostille.",15));TextView log=label(history,16);body.addView(log);input=new EditText(this);input.setHint("Kirjoita testiviesti");input.setText(draft);body.addView(input);button(body,"Testaa lähetys",()->{String s=input.getText().toString().trim();if(!s.isEmpty()){history+="Sinä (testi): "+s+"\nEi lähetetty: palvelin puuttuu.\n\n";log.setText(history);input.setText("");}});break;
 case "Toiminta":body.addView(label("Ei reaaliaikaista dataa.\n\nEsimerkkitutkimus: attention head stability\n\nTutkimukset, reflektiot ja kysymykset tulevat myöhemmin samasta Ghost Coresta.",17));break;
 case "Kone":body.addView(label("Esimerkkilukemat – eivät mittauksia\n\nCPU 59 °C\nGPU 53 °C\nPPT 89 W",20));break;
 case "Asetukset":body.addView(label("Palvelimen osoite (vain luonnos, ei verkkoyhteyttä)",16));EditText url=new EditText(this);url.setSingleLine(true);url.setHint("https://ghost.example");url.setText(getPreferences(0).getString("url",""));body.addView(url);button(body,"Tallenna luonnos",()->{getPreferences(0).edit().putString("url",url.getText().toString()).apply();Toast.makeText(this,"Tallennettu paikallisesti",Toast.LENGTH_SHORT).show();});break;
 }}
}
