package fr.local.ps4server
import android.app.Activity
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.content.Intent
import android.net.Uri
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.*
import java.io.File
import java.net.InetSocketAddress
import java.net.Socket
import java.io.*
import java.util.concurrent.Executors

class FtpExplorerActivity : Activity() {
 private val worker=Executors.newSingleThreadExecutor()
 private var ftp:FtpClient?=null
 private lateinit var host:EditText
 private lateinit var port:EditText
 private lateinit var user:EditText
 private lateinit var pass:EditText
 private lateinit var path:EditText
 private lateinit var status:TextView
 private lateinit var listing:LinearLayout
 private lateinit var login:LinearLayout
 private lateinit var browser:LinearLayout
 private lateinit var actions:LinearLayout
 private lateinit var permission:Button
 private lateinit var ps4:TextView
 private lateinit var phone:TextView
 private var phoneMode=false
 private var phoneDir=Environment.getExternalStorageDirectory()
 private val selected=linkedSetOf<String>()
 private var copied=listOf<String>()
 private var copiedPhone=false
 private var copiedPath="/"
 private val bg=Color.rgb(5,8,22)
 private val panel=Color.rgb(17,22,43)
 private val white=Color.rgb(246,247,255)
 private val muted=Color.rgb(165,174,205)
 private fun dp(n:Int)=(n*resources.displayMetrics.density).toInt()
 private fun box(c:Int,r:Int=16,s:Int=0)=GradientDrawable().apply{setColor(c);cornerRadius=dp(r).toFloat();if(s!=0)setStroke(dp(1),s)}
 private fun glow()=GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,intArrayOf(Color.rgb(195,40,255),Color.rgb(25,105,255))).apply{cornerRadius=dp(16).toFloat()}
 private fun txt(t:String,z:Float,c:Int=white)=TextView(this).apply{text=t;textSize=z;setTextColor(c)}
 private fun edit(h:String,v:String)=EditText(this).apply{hint=h;setText(v);textSize=15f;setSingleLine(true);setTextColor(white);setHintTextColor(muted);setPadding(dp(12),dp(8),dp(12),dp(8));background=box(bg,13,Color.rgb(83,72,150))}
 private fun btn(t:String,main:Boolean=false)=Button(this).apply{text=t;textSize=14f;isAllCaps=false;setTextColor(white);stateListAnimator=null;background=if(main)glow() else box(panel,14,Color.rgb(72,78,145))}
 override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);build()}
 private fun build(){
  val root=LinearLayout(this).apply{orientation=1;setPadding(dp(14),dp(16),dp(14),dp(12));setBackgroundColor(bg)}
  root.addView(txt("✦  AFTERGLOW                                      PS4",22f).apply{typeface=Typeface.DEFAULT_BOLD;setPadding(0,0,0,dp(14))})
  login=LinearLayout(this).apply{orientation=1;setPadding(dp(16),dp(18),dp(16),dp(18));background=box(panel,22,Color.rgb(75,48,145))}
  login.addView(txt("Connexion FTP",25f).apply{typeface=Typeface.DEFAULT_BOLD})
  login.addView(txt("Connecte-toi au serveur FTP de ta PS4",13f,muted))
  val p=getSharedPreferences("ftp_settings",MODE_PRIVATE)
  host=edit("Adresse IP",p.getString("host","")?:"")
  port=edit("Port",p.getString("port","2121")?:"2121")
  user=edit("Utilisateur",p.getString("user","anonymous")?:"anonymous")
  pass=edit("Mot de passe (facultatif)",p.getString("pass","")?:"");pass.inputType=129
  listOf(host,port,user,pass).forEach{login.addView(it,LinearLayout.LayoutParams(-1,dp(52)).apply{topMargin=dp(10)})}
  val connect=btn("⌁   SE CONNECTER",true)
  login.addView(connect,LinearLayout.LayoutParams(-1,dp(58)).apply{topMargin=dp(16)})
  connect.setOnClickListener{connect()}
  permission=btn("AUTORISER LES FICHIERS DU TÉLÉPHONE")
  login.addView(permission,LinearLayout.LayoutParams(-1,dp(46)).apply{topMargin=dp(9)})
  permission.setOnClickListener{requestPermission()}
  root.addView(login)
  browser=LinearLayout(this).apply{orientation=1;visibility=View.GONE}
  val header=LinearLayout(this).apply{orientation=0;gravity=Gravity.CENTER_VERTICAL}
  val titles=LinearLayout(this).apply{orientation=1}
  titles.addView(txt("Explorateur de fichiers",21f).apply{typeface=Typeface.DEFAULT_BOLD})
  status=txt("● Connecté à la PS4",12f,Color.rgb(0,220,105));titles.addView(status)
  header.addView(titles,LinearLayout.LayoutParams(0,-2,1f))
  header.addView(txt("FTP",14f,Color.GREEN).apply{gravity=Gravity.CENTER;background=box(Color.rgb(0,80,45),24,Color.GREEN);setPadding(dp(13),dp(7),dp(13),dp(7))})
  header.addView(txt("⏻",27f).apply{gravity=Gravity.CENTER;background=box(Color.rgb(125,20,55),14,Color.RED);setPadding(dp(10),dp(2),dp(10),dp(2));setOnClickListener{try{ftp?.close()}catch(_:Exception){};ftp=null;login.visibility=View.VISIBLE;browser.visibility=View.GONE}},LinearLayout.LayoutParams(dp(52),dp(46)).apply{leftMargin=dp(9)})
  browser.addView(header,LinearLayout.LayoutParams(-1,dp(60)))
  val nav=LinearLayout(this).apply{orientation=0;gravity=Gravity.CENTER_VERTICAL}
  val up=btn("⌂");path=edit("Chemin","/");val refresh=btn("↻")
  nav.addView(up,LinearLayout.LayoutParams(dp(48),dp(48)))
  nav.addView(path,LinearLayout.LayoutParams(0,dp(48),1f).apply{leftMargin=dp(6);rightMargin=dp(6)})
  nav.addView(refresh,LinearLayout.LayoutParams(dp(48),dp(48)))
  up.setOnClickListener{goUp()};refresh.setOnClickListener{if(phoneMode)listPhone() else listRemote()}
  browser.addView(nav,LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(6);bottomMargin=dp(7)})
  val tabs=LinearLayout(this).apply{orientation=0;background=box(panel,16,Color.rgb(58,65,125));setPadding(dp(3),dp(3),dp(3),dp(3))}
  ps4=txt("PS4 (FTP)",13f).apply{gravity=Gravity.CENTER;typeface=Typeface.DEFAULT_BOLD;background=glow()}
  phone=txt("Fichiers du téléphone",13f).apply{gravity=Gravity.CENTER;typeface=Typeface.DEFAULT_BOLD}
  tabs.addView(ps4,LinearLayout.LayoutParams(0,dp(50),1f));tabs.addView(phone,LinearLayout.LayoutParams(0,dp(50),1f))
  ps4.setOnClickListener{switch(false)};phone.setOnClickListener{switch(true)}
  browser.addView(tabs,LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(8)})
  val scroll=ScrollView(this).apply{isFillViewport=true;background=box(panel,16,Color.rgb(40,58,115))}
  listing=LinearLayout(this).apply{orientation=1;setPadding(dp(7),dp(5),dp(7),dp(5))}
  scroll.addView(listing);browser.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
  actions=LinearLayout(this).apply{orientation=0;gravity=Gravity.CENTER;background=box(Color.rgb(28,17,58),16,Color.rgb(190,70,255));visibility=View.GONE}
  browser.addView(actions,LinearLayout.LayoutParams(-1,dp(62)).apply{topMargin=dp(8)})
  root.addView(browser,LinearLayout.LayoutParams(-1,0,1f))
  setContentView(root);refreshPermission()
 }
 private fun connect(){
  val h=host.text.toString().trim();val n=port.text.toString().toIntOrNull()?:2121
  if(h.isBlank()||n !in 1..65535){toast("Adresse IP ou port invalide");return}
  val u=user.text.toString();val pw=pass.text.toString()
  getSharedPreferences("ftp_settings",MODE_PRIVATE).edit().putString("host",h).putString("port",n.toString()).putString("user",u).putString("pass",pw).apply()
  toast("Connexion FTP en cours…")
  worker.execute{try{ftp?.close();ftp=FtpClient(h,n,u,pw);runOnUiThread{login.visibility=View.GONE;browser.visibility=View.VISIBLE;switch(false)}}catch(e:Exception){ftp=null;runOnUiThread{toast("Connexion impossible : "+(e.message?:"erreur FTP"))}}}
 }
 private fun switch(local:Boolean){phoneMode=local;selected.clear();ps4.background=if(local)box(panel)else glow();phone.background=if(local)glow()else box(panel);refreshActions();if(local){if(android.os.Build.VERSION.SDK_INT>=30&&!Environment.isExternalStorageManager()){requestPermission();return};phoneDir=Environment.getExternalStorageDirectory();listPhone()}else listRemote()}
 private fun goUp(){if(phoneMode){phoneDir.parentFile?.let{phoneDir=it;listPhone()}}else{val s=path.text.toString().trimEnd('/');path.setText(s.substringBeforeLast('/',"").ifBlank{"/"});listRemote()}}
 private fun listRemote(){val client=ftp?:return;val dir=path.text.toString().ifBlank{"/"};worker.execute{try{val all=client.list(dir).sortedWith(compareByDescending<Entry>{it.directory}.thenBy{it.name.lowercase()});runOnUiThread{status.text="● Connecté : "+host.text+":"+port.text;listing.removeAllViews();all.forEach{row(it.name,it.directory,false)};refreshActions()}}catch(e:Exception){runOnUiThread{status.text="Erreur FTP : "+e.message}}}}
 private fun listPhone(){path.setText(phoneDir.absolutePath);listing.removeAllViews();phoneDir.listFiles()?.sortedWith(compareBy<File>{!it.isDirectory}.thenBy{it.name.lowercase()})?.forEach{row(it.name,it.isDirectory,true,it.length())};refreshActions()}
 private fun row(name:String,dir:Boolean,local:Boolean,size:Long=0){
  val line=LinearLayout(this).apply{orientation=0;gravity=Gravity.CENTER_VERTICAL;setPadding(dp(8),dp(9),dp(8),dp(9));if(name in selected)background=box(Color.rgb(65,35,115),12)}
  line.addView(txt(if(dir)"📁"else"▤",22f),LinearLayout.LayoutParams(dp(42),dp(42)))
  val info=LinearLayout(this).apply{orientation=1}
  info.addView(txt(name,15f).apply{typeface=Typeface.DEFAULT_BOLD;maxLines=1;ellipsize=android.text.TextUtils.TruncateAt.MIDDLE})
  info.addView(txt(if(dir)"Dossier"else if(local)android.text.format.Formatter.formatFileSize(this@FtpExplorerActivity,size)else"Fichier",11f,muted))
  line.addView(info,LinearLayout.LayoutParams(0,-2,1f));listing.addView(line)
  line.setOnClickListener{if(selected.isNotEmpty())toggle(name,line)else if(dir){if(local){phoneDir=File(phoneDir,name);listPhone()}else{val cur=path.text.toString().trimEnd('/');path.setText(if(name=="..")cur.substringBeforeLast('/',"").ifBlank{"/"}else if(cur.isBlank())"/"+name else cur+"/"+name);listRemote()}}else if(local)toggle(name,line)else download(name)}
  line.setOnLongClickListener{toggle(name,line);true}
 }
 private fun toggle(n:String,v:LinearLayout){if(!selected.add(n))selected.remove(n);v.background=if(n in selected)box(Color.rgb(65,35,115),12)else null;refreshActions()}
 private fun refreshActions(){if(!::actions.isInitialized)return;actions.removeAllViews();actions.visibility=if(selected.isEmpty())View.GONE else View.VISIBLE;if(selected.isEmpty())return
  listOf("Copier","Couper","Coller",if(phoneMode)"Envoyer"else"Télécharger","Supprimer").forEach{a->actions.addView(txt(a,10f).apply{gravity=Gravity.CENTER;typeface=Typeface.DEFAULT_BOLD;setOnClickListener{act(a)}},LinearLayout.LayoutParams(0,-1,1f))}
 }
 private fun act(a:String){when(a){
  "Copier","Couper"->{copied=selected.toList();copiedPhone=phoneMode;copiedPath=if(phoneMode)phoneDir.absolutePath else path.text.toString();selected.clear();refreshActions();toast("Sélection prête")}
  "Coller"->{if(copied.isEmpty()){toast("Rien à coller");return};if(copiedPhone&&!phoneMode)copied.forEach{upload(File(copiedPath,it))}else if(!copiedPhone&&phoneMode)copied.forEach{downloadToPhone(it)}else toast("Passe dans l’autre onglet pour coller");selected.clear();refreshActions()}
  "Envoyer","Télécharger"->{if(phoneMode)selected.forEach{upload(File(phoneDir,it))}else selected.forEach{download(it)}}
  "Supprimer"->{if(phoneMode){selected.forEach{File(phoneDir,it).deleteRecursively()};selected.clear();listPhone()}else{toast("Suppression FTP non activée");selected.clear();refreshActions()}}
 }}
 private fun upload(f:File){val c=ftp?:return;if(!f.isFile){toast("Sélectionne un fichier");return};val dest=path.text.toString().trimEnd('/')+"/"+f.name;worker.execute{try{c.upload(f,dest);runOnUiThread{toast("Envoyé : "+f.name);listRemote()}}catch(e:Exception){runOnUiThread{toast("Envoi impossible : "+e.message)}}}}
 private fun downloadToPhone(n:String){val c=ftp?:return;val remote=copiedPath.trimEnd('/')+"/"+n;worker.execute{try{c.download(remote,File(phoneDir,n));runOnUiThread{toast("Copié sur le téléphone");listPhone()}}catch(e:Exception){runOnUiThread{toast("Téléchargement impossible : "+e.message)}}}}
 private fun download(n:String){val c=ftp?:return;val remote=path.text.toString().trimEnd('/')+"/"+n;val f=File(getExternalFilesDir("Downloads")?:filesDir,n);worker.execute{try{c.download(remote,f);runOnUiThread{toast("Téléchargé dans Afterglow/Downloads")}}catch(e:Exception){runOnUiThread{toast("Téléchargement impossible : "+e.message)}}}}
 private fun requestPermission(){if(android.os.Build.VERSION.SDK_INT>=30){try{startActivity(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,Uri.parse("package:"+packageName)))}catch(_:Exception){startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))}}else toast("Utilise le sélecteur Android")}
 private fun refreshPermission(){if(!::permission.isInitialized)return;permission.visibility=if(android.os.Build.VERSION.SDK_INT>=30&&Environment.isExternalStorageManager())View.GONE else View.VISIBLE}
 override fun onResume(){super.onResume();refreshPermission()}
 private fun toast(s:String)=Toast.makeText(this,s,Toast.LENGTH_SHORT).show()
 override fun onDestroy(){try{ftp?.close()}catch(_:Exception){};worker.shutdown();super.onDestroy()}
    data class Entry(val name: String, val directory: Boolean)

    private class FtpClient(host: String, port: Int, username: String, password: String) {
        private val control = Socket()
        private val reader: BufferedReader
        private val writer: BufferedWriter

        init {
            control.connect(InetSocketAddress(host, port), 7000)
            control.soTimeout = 15000
            reader = BufferedReader(InputStreamReader(control.getInputStream(), Charsets.UTF_8))
            writer = BufferedWriter(OutputStreamWriter(control.getOutputStream(), Charsets.UTF_8))
            expect(readReply(), 220)
            command("USER $username", 230, 331).also { code ->
                if (code == 331) command("PASS $password", 230)
            }
            command("TYPE I", 200)
        }

        @Synchronized private fun readReply(): String {
            val first = reader.readLine() ?: error("Réponse FTP absente")
            if (first.length >= 4 && first[3] == '-') {
                val marker = first.substring(0, 3) + " "
                while (true) {
                    val line = reader.readLine() ?: error("Réponse FTP incomplète")
                    if (line.startsWith(marker)) return line
                }
            }
            return first
        }

        @Synchronized private fun command(value: String, vararg expected: Int): Int {
            writer.write(value + "\r\n")
            writer.flush()
            val reply = readReply()
            val code = reply.take(3).toIntOrNull() ?: error(reply)
            if (code !in expected) error(reply)
            return code
        }

        private fun expect(reply: String, vararg expected: Int) {
            val code = reply.take(3).toIntOrNull() ?: error(reply)
            if (code !in expected) error(reply)
        }

        private fun dataSocket(): Socket {
            val response = synchronized(this) { command("PASV", 227); lastReply }
            val numbers = Regex("(\\d{1,3}),\\s*(\\d{1,3}),\\s*(\\d{1,3}),\\s*(\\d{1,3}),\\s*(\\d{1,3}),\\s*(\\d{1,3})")
                .find(response)?.groupValues?.drop(1)?.map { it.toInt() } ?: error("Réponse PASV invalide : $response")
            val ip = numbers.take(4).joinToString(".")
            val dataPort = numbers[4] * 256 + numbers[5]
            return Socket().apply { connect(InetSocketAddress(ip, dataPort), 7000); soTimeout = 30000 }
        }

        @Volatile private var lastReply = ""
        @Synchronized private fun pasv(): Socket {
            writer.write("PASV\r\n"); writer.flush()
            lastReply = readReply()
            expect(lastReply, 227)
            val n = Regex("(\\d{1,3}),(\\d{1,3}),(\\d{1,3}),(\\d{1,3}),(\\d{1,3}),(\\d{1,3})")
                .find(lastReply)?.groupValues?.drop(1)?.map { it.toInt() } ?: error("PASV invalide")
            return Socket().apply {
                connect(InetSocketAddress(n.take(4).joinToString("."), n[4] * 256 + n[5]), 7000)
                soTimeout = 30000
            }
        }

        @Synchronized fun list(directory: String): List<Entry> {
            command("CWD $directory", 250)
            val data = pasv()
            command("LIST", 125, 150)
            val lines = data.getInputStream().bufferedReader().readLines()
            data.close()
            expect(readReply(), 226, 250)
            return lines.mapNotNull { line ->
                val parts = line.trim().split(Regex("\\s+"), limit = 9)
                if (parts.size < 9) null else {
                    val name = parts[8]
                    if (name == "." || name.isBlank()) null
                    else Entry(name, parts[0].startsWith("d") || parts[0].startsWith("l"))
                }
            }
        }

        @Synchronized fun download(remote: String, target: File) {
            val data = pasv()
            command("RETR $remote", 125, 150)
            data.getInputStream().use { input -> target.outputStream().use { output -> input.copyTo(output) } }
            expect(readReply(), 226, 250)
        }

        @Synchronized fun upload(source: File, remote: String) {
            val data = pasv()
            command("STOR $remote", 125, 150)
            source.inputStream().use { input -> data.getOutputStream().use { output -> input.copyTo(output) } }
            expect(readReply(), 226, 250)
        }

        @Synchronized fun close() {
            try { command("QUIT", 221) } catch (_: Exception) {}
            try { control.close() } catch (_: Exception) {}
        }
    }
}
