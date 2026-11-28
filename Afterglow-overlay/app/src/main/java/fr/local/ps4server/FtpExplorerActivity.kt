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
 @Volatile private var ftp:FtpClient?=null
 @Volatile private var connectionRequest=0
 @Volatile private var activityDestroyed=false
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
 private lateinit var progressPanel:LinearLayout
 private lateinit var progressLabel:TextView
 private lateinit var progressBar:ProgressBar
 private lateinit var permission:Button
 private lateinit var ps4:TextView
 private lateinit var phone:TextView
 private var phoneMode=false
 private val phoneRoot=Environment.getExternalStorageDirectory()
 private var phoneDir=phoneRoot
 private var remoteDir="/"
 private val selected=linkedSetOf<String>()
 private var copied=listOf<String>()
 private var copiedPhone=false
 private var copiedPath="/"
 private var cutOperation=false
 private var listingRequest=0
 private var operationInProgress=false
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
  login=LinearLayout(this).apply{orientation=1;setPadding(dp(16),dp(18),dp(16),dp(18));background=box(panel,22,Color.rgb(75,48,145))}
  login.addView(txt("✦  AFTERGLOW  PS4",22f).apply{typeface=Typeface.DEFAULT_BOLD})
  login.addView(txt("Connexion FTP",25f).apply{typeface=Typeface.DEFAULT_BOLD;setPadding(0,dp(12),0,0)})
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
  path=edit("Chemin","/")
  status=txt("● Connecté à la PS4",12f,Color.rgb(0,220,105))
  val tabs=LinearLayout(this).apply{orientation=0;background=box(panel,18,Color.rgb(58,65,125));setPadding(dp(3),dp(3),dp(3),dp(3))}
  ps4=txt("PS4 (FTP)",16f).apply{gravity=Gravity.CENTER;typeface=Typeface.DEFAULT_BOLD;background=glow()}
  phone=txt("Fichiers du téléphone",16f).apply{gravity=Gravity.CENTER;typeface=Typeface.DEFAULT_BOLD}
  tabs.addView(ps4,LinearLayout.LayoutParams(0,dp(64),1f));tabs.addView(phone,LinearLayout.LayoutParams(0,dp(64),1f))
  ps4.setOnClickListener{if(phoneMode)switch(false)else listRemote()}
  ps4.setOnLongClickListener{disconnect();true}
  phone.setOnClickListener{if(!phoneMode)switch(true)else listPhone()}
  val disconnectButton=txt("×",25f,white).apply{gravity=Gravity.CENTER;setOnClickListener{disconnect()};contentDescription="Déconnecter le FTP"}
  tabs.addView(disconnectButton,LinearLayout.LayoutParams(dp(42),dp(64)))
  browser.addView(tabs,LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(9)})
  progressPanel=LinearLayout(this).apply{orientation=1;setPadding(dp(13),dp(9),dp(13),dp(9));background=box(panel,14,Color.rgb(100,70,170));visibility=View.GONE}
  progressLabel=txt("Opération en cours…",13f,white)
  progressBar=ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal).apply{isIndeterminate=false;max=100;progress=0;progressTintList=android.content.res.ColorStateList.valueOf(Color.rgb(178,75,255));progressBackgroundTintList=android.content.res.ColorStateList.valueOf(Color.rgb(55,43,85))}
  progressPanel.addView(progressLabel)
  progressPanel.addView(progressBar,LinearLayout.LayoutParams(-1,dp(7)).apply{topMargin=dp(8)})
  browser.addView(progressPanel,LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(8)})
  val scroll=ScrollView(this).apply{isFillViewport=true;background=box(panel,18,Color.rgb(40,58,115))}
  listing=LinearLayout(this).apply{orientation=1;setPadding(dp(9),dp(7),dp(9),dp(7))}
  scroll.addView(listing);browser.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
  actions=LinearLayout(this).apply{orientation=0;gravity=Gravity.CENTER;background=box(Color.rgb(28,17,58),16,Color.rgb(190,70,255));visibility=View.GONE}
  browser.addView(actions,LinearLayout.LayoutParams(-1,dp(62)).apply{topMargin=dp(8)})
  root.addView(browser,LinearLayout.LayoutParams(-1,0,1f))
  setContentView(root);refreshPermission()
 }
 private fun disconnect(){
  connectionRequest++
  listingRequest++
  val previous=ftp
  ftp=null
  if(previous!=null) worker.execute { try { previous.close() } catch(_:Exception){} }
  login.visibility=View.VISIBLE
  browser.visibility=View.GONE
  phoneMode=false
  remoteDir="/"
  phoneDir=phoneRoot
  selected.clear()
  copied=emptyList()
  cutOperation=false
  refreshActions()
 }
 private fun connect(){
  val h=host.text.toString().trim();val n=port.text.toString().toIntOrNull()?:2121
  if(h.isBlank()||n !in 1..65535){toast("Adresse IP ou port invalide");return}
  val u=user.text.toString();val pw=pass.text.toString()
  getSharedPreferences("ftp_settings",MODE_PRIVATE).edit().putString("host",h).putString("port",n.toString()).putString("user",u).putString("pass",pw).apply()
  toast("Connexion FTP en cours…")
  val request=++connectionRequest
  worker.execute{
   var candidate:FtpClient?=null
   try{
    candidate=FtpClient(h,n,u,pw)
    if(request!=connectionRequest || activityDestroyed){candidate.close();return@execute}
    ftp=candidate
    postUi{
     if(request!=connectionRequest)return@postUi
     login.visibility=View.GONE
     browser.visibility=View.VISIBLE
     switch(false)
    }
   }catch(e:Exception){
    try{candidate?.close()}catch(_:Exception){}
    if(request==connectionRequest)ftp=null
    postUi{if(request==connectionRequest)toast("Connexion impossible : "+(e.message?:"erreur FTP"))}
   }
  }
 }
 private fun switch(local:Boolean){
  phoneMode=local
  listingRequest++
  selected.clear()
  ps4.background=if(local)box(panel)else glow()
  phone.background=if(local)glow()else box(panel)
  refreshActions()
  if(local){
   if(android.os.Build.VERSION.SDK_INT>=30&&!Environment.isExternalStorageManager()){
    listing.removeAllViews();listing.addView(txt("Autorise l’accès aux fichiers du téléphone",16f,muted));requestPermission();return
   }
   listPhone()
  }else listRemote()
 }
 private fun goUp(){if(phoneMode){if(phoneDir.canonicalFile!=phoneRoot.canonicalFile)phoneDir.parentFile?.let{phoneDir=it.canonicalFile;listPhone()}}else{remoteDir=remoteDir.trimEnd('/').substringBeforeLast('/',"").ifBlank{"/"};listRemote()}}
 private fun listRemote(){
  val client=ftp
  if(client==null){listingRequest++;listing.removeAllViews();listing.addView(txt("Connecte-toi au serveur FTP de ta PS4",16f,muted));return}
  val request=++listingRequest
  val dir=remoteDir.ifBlank{"/"}
  listing.removeAllViews()
  listing.addView(txt("Chargement des fichiers PS4…",15f,muted).apply{setPadding(dp(16),dp(20),dp(16),dp(20))})
  worker.execute{
   try{
    val all=client.list(dir).sortedWith(compareByDescending<Entry>{it.directory}.thenBy{it.name.lowercase()})
    postUi{
     if(request!=listingRequest||phoneMode)return@postUi
     status.text="● Connecté : "+host.text+":"+port.text
     listing.removeAllViews()
     if(dir.trimEnd('/').isNotEmpty()) row("..",true,false)
     if(all.isEmpty())listing.addView(txt("Ce dossier PS4 est vide",15f,muted).apply{setPadding(dp(16),dp(20),dp(16),dp(20))})
     else all.forEach{row(it.name,it.directory,false)}
     refreshActions()
    }
   }catch(e:Exception){
    postUi{
     if(request!=listingRequest||phoneMode)return@postUi
     status.text="Erreur FTP : "+(e.message?:"connexion interrompue")
     listing.removeAllViews()
     listing.addView(txt("Impossible de charger les fichiers PS4. Vérifie la connexion FTP.\n"+(e.message?:""),14f,muted).apply{setPadding(dp(16),dp(20),dp(16),dp(20))})
     refreshActions()
    }
   }
  }
 }
 private fun listPhone(){
  listingRequest++
  listing.removeAllViews()
  if(phoneDir.canonicalFile!=phoneRoot.canonicalFile)row("..",true,true)
  val files=phoneDir.listFiles()?.sortedWith(compareBy<File>{!it.isDirectory}.thenBy{it.name.lowercase()})
  if(files==null){
   listing.addView(txt("Impossible de lire ce dossier du téléphone",15f,muted).apply{setPadding(dp(16),dp(20),dp(16),dp(20))})
  }else if(files.isEmpty()){
   listing.addView(txt("Ce dossier du téléphone est vide",15f,muted).apply{setPadding(dp(16),dp(20),dp(16),dp(20))})
  }else files.forEach{row(it.name,it.isDirectory,true,it.length())}
  refreshActions()
 }
 private fun fileIcon(name:String,dir:Boolean):String{
  if(dir)return "📁"
  return when(name.substringAfterLast('.', "").lowercase()){
   "apk"->"📱"
   "pkg"->"🎮"
   "zip","7z","rar","tar","gz"->"🗜️"
   "jpg","jpeg","png","gif","webp"->"🖼️"
   "mp4","mkv","avi","mov"->"🎬"
   "mp3","wav","flac","ogg"->"🎵"
   "pdf"->"📕"
   "txt","log","md"->"📝"
   "elf","bin","dat","data"->"⚙️"
   "exe","msi"->"💿"
   else->"📄"
  }
 }
 private fun row(name:String,dir:Boolean,local:Boolean,size:Long=0){
  val line=LinearLayout(this).apply{orientation=0;gravity=Gravity.CENTER_VERTICAL;setPadding(dp(12),dp(15),dp(12),dp(15));if(name in selected)background=box(Color.rgb(65,35,115),14)}
  line.addView(txt(fileIcon(name,dir),30f),LinearLayout.LayoutParams(dp(58),dp(58)))
  val info=LinearLayout(this).apply{orientation=1}
  info.addView(txt(name,19f).apply{typeface=Typeface.DEFAULT_BOLD;maxLines=1;ellipsize=android.text.TextUtils.TruncateAt.MIDDLE})
  info.addView(txt(if(dir)"Dossier"else if(local)android.text.format.Formatter.formatFileSize(this@FtpExplorerActivity,size)else"Fichier",14f,muted))
  line.addView(info,LinearLayout.LayoutParams(0,-2,1f));listing.addView(line)
  line.setOnClickListener{if(selected.isNotEmpty())toggle(name,line)else if(dir){if(local){phoneDir=if(name=="..")phoneDir.parentFile?:phoneDir else File(phoneDir,name).canonicalFile;listPhone()}else{val cur=remoteDir.trimEnd('/');remoteDir=if(name=="..")cur.substringBeforeLast('/',"").ifBlank{"/"}else if(cur.isBlank())"/"+name else cur+"/"+name;listRemote()}}else if(local)toggle(name,line)else download(name)}
  line.setOnLongClickListener{toggle(name,line);true}
 }
 private fun toggle(n:String,v:LinearLayout){if(!selected.add(n))selected.remove(n);v.background=if(n in selected)box(Color.rgb(65,35,115),12)else null;refreshActions()}
 private fun refreshActions(){
  if(!::actions.isInitialized)return
  actions.removeAllViews()
  val options=mutableListOf<Pair<String,String>>()
  if(!operationInProgress && selected.isNotEmpty()) options.addAll(listOf("Copier" to "⧉","Couper" to "✂","Supprimer" to "🗑"))
  if(!operationInProgress && copied.isNotEmpty()) options.add("Coller" to "📋")
  actions.visibility=if(options.isEmpty())View.GONE else View.VISIBLE
  options.forEach{(action,icon)->
   val item=LinearLayout(this).apply{
    orientation=LinearLayout.VERTICAL
    gravity=Gravity.CENTER
    isClickable=true
    isFocusable=true
    setPadding(dp(4),dp(5),dp(4),dp(5))
    addView(txt(icon,21f).apply{gravity=Gravity.CENTER})
    addView(txt(action,11f,white).apply{gravity=Gravity.CENTER;typeface=Typeface.DEFAULT_BOLD})
    setOnClickListener{act(action)}
   }
   actions.addView(item,LinearLayout.LayoutParams(0,-1,1f))
  }
 }
 private fun showProgress(message:String,done:Long?=null,total:Long?=null){
  postUi{
   if(!::progressPanel.isInitialized)return@postUi
   progressPanel.visibility=View.VISIBLE
   progressLabel.text=if(done!=null && total!=null && total>0) "$message — ${(done*100/total).coerceIn(0,100)}%" else message
   progressBar.isIndeterminate=false
   progressBar.progress=if(done!=null && total!=null && total>0) (done*100/total).toInt().coerceIn(0,100) else 0
  }
 }
 private fun hideProgress(){
  postUi{if(::progressPanel.isInitialized){progressPanel.visibility=View.GONE;progressBar.progress=0}}
 }
 private fun finishOperation(){
  postUi{operationInProgress=false;hideProgress();refreshActions()}
 }
 private fun act(a:String){when(a){
  "Copier","Couper"->{
   copied=selected.toList();copiedPhone=phoneMode
   copiedPath=if(phoneMode)phoneDir.absolutePath else remoteDir
   cutOperation=a=="Couper";selected.clear();refreshActions()
   toast(if(cutOperation)"Prêt à déplacer"else"Éléments copiés")
  }
  "Coller"->{
   if(copied.isEmpty()){toast("Rien à coller");return}
   if(copiedPhone==phoneMode){toast("Le collage doit se faire dans l’autre onglet");return}
   val names=copied.toList();val sourceLocal=copiedPhone;val sourcePath=copiedPath
   val move=cutOperation;val c=ftp
   if(c==null){toast("Connexion FTP perdue");return}
   operationInProgress=true
   postUi{refreshActions()}
   worker.execute{try{
    names.forEachIndexed{index,name->
     showProgress("${if(move)"Déplacement"else"Copie"} : ${index+1}/${names.size} — $name",0,100)
     if(sourceLocal){val source=File(sourcePath,name);uploadRecursively(source,remotePath(remoteDir,name),c){file,done,total->showProgress("Envoi : $file",done,total)}}
     else {val target=File(phoneDir,name);downloadRecursively(remotePath(sourcePath,name),target,c){file,done,total->showProgress("Téléchargement : $file",done,total)}}
     if(move){
      showProgress("Suppression de la source : $name",((index+1)*100L)/names.size,100)
      if(sourceLocal){if(!File(sourcePath,name).deleteRecursively()) error("Impossible de supprimer la source locale après le transfert")}
      else c.delete(remotePath(sourcePath,name)){entry->showProgress("Suppression : $entry",((index+1)*100L)/names.size,100)}
     }
    }
    postUi{operationInProgress=false;hideProgress();copied= emptyList();cutOperation=false;refreshActions();toast(if(move)"Déplacement terminé"else"Copie terminée");if(phoneMode)listPhone()else listRemote()}
   }catch(e:Exception){postUi{operationInProgress=false;hideProgress();refreshActions();toast("Opération interrompue : "+(e.message?:"erreur FTP"))}}}
  }
  "Supprimer"->{val names=selected.toList();selected.clear();operationInProgress=true;refreshActions();if(phoneMode){worker.execute{val failed=mutableListOf<String>();names.forEachIndexed{index,name->showProgress("Suppression : ${index+1}/${names.size} — $name",((index)*100L)/names.size,100);if(!File(phoneDir,name).deleteRecursively())failed.add(name)};postUi{operationInProgress=false;hideProgress();refreshActions();toast(if(failed.isEmpty())"Suppression terminée" else "Suppression impossible : "+failed.joinToString());listPhone()}}}else{val c=ftp?:run{operationInProgress=false;refreshActions();return};worker.execute{try{names.forEachIndexed{index,name->showProgress("Suppression : ${index+1}/${names.size} — $name",((index)*100L)/names.size,100);c.delete(remotePath(remoteDir,name)){entry->showProgress("Suppression : $entry",((index+1)*100L)/names.size,100)}};postUi{operationInProgress=false;hideProgress();refreshActions();toast("Suppression terminée");listRemote()}}catch(e:Exception){postUi{operationInProgress=false;hideProgress();refreshActions();toast("Suppression impossible : "+e.message);listRemote()}}}}}
 } }
 private fun remotePath(parent:String,name:String):String{val base=parent.trim().trimEnd('/');return (if(base.isEmpty())"" else base)+"/"+name}
 private fun ensureRemoteDirectory(destination:String,c:FtpClient){try{c.makeDirectory(destination)}catch(e:Exception){try{c.list(destination)}catch(_:Exception){throw e}}}
 private fun uploadRecursively(source:File,destination:String,c:FtpClient,onFile:(String,Long,Long)->Unit={_,_,_->}){
  if(source.isDirectory){ensureRemoteDirectory(destination,c);source.listFiles()?.forEach{uploadRecursively(it,remotePath(destination,it.name),c,onFile)}?:error("Dossier local illisible")}
  else c.upload(source,destination){done,total->onFile(source.name,done,total)}
 }
 private fun downloadRecursively(source:String,target:File,c:FtpClient,onFile:(String,Long,Long)->Unit={_,_,_->}){
  // Only a definitive FTP "not a directory" response selects file download.
  // Transport errors and failures while reading LIST are propagated.
  val entries=c.listOrNull(source)
  if(entries==null){
   target.parentFile?.let { if(!it.exists()&&!it.mkdirs()) error("Impossible de créer le dossier local") }
   c.download(source,target){done,total->onFile(target.name,done,total)}
   return
  }
  if(!target.exists()&&!target.mkdirs())error("Impossible de créer le dossier local")
  entries.forEach{downloadRecursively(remotePath(source,it.name),File(target,it.name),c,onFile)}
 }
 private fun upload(f:File){val c=ftp?:return;val dest=remotePath(remoteDir,f.name);worker.execute{try{uploadRecursively(f,dest,c);postUi{toast("Envoyé : "+f.name);listRemote()}}catch(e:Exception){postUi{toast("Envoi impossible : "+e.message)}}}}
 private fun downloadToPhone(n:String){val c=ftp?:return;val remote=remotePath(copiedPath,n);worker.execute{try{downloadRecursively(remote,File(phoneDir,n),c);postUi{toast("Copié sur le téléphone");listPhone()}}catch(e:Exception){postUi{toast("Téléchargement impossible : "+e.message)}}}}
 private fun download(n:String){val c=ftp?:return;val remote=remotePath(remoteDir,n);val f=File(getExternalFilesDir("Downloads")?:filesDir,n);worker.execute{try{f.parentFile?.mkdirs();downloadRecursively(remote,f,c);postUi{toast("Téléchargé dans Afterglow/Downloads")}}catch(e:Exception){postUi{toast("Téléchargement impossible : "+e.message)}}}}
 private fun requestPermission(){if(android.os.Build.VERSION.SDK_INT>=30){try{startActivity(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,Uri.parse("package:"+packageName)))}catch(_:Exception){startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))}}else toast("Utilise le sélecteur Android")}
 private fun refreshPermission(){if(!::permission.isInitialized)return;permission.visibility=if(android.os.Build.VERSION.SDK_INT>=30&&Environment.isExternalStorageManager())View.GONE else View.VISIBLE}
 override fun onResume(){
  super.onResume();refreshPermission()
  if(phoneMode && android.os.Build.VERSION.SDK_INT>=30 && Environment.isExternalStorageManager()) listPhone()
 }
 private fun postUi(action:()->Unit){
  if(activityDestroyed)return
  runOnUiThread{if(!activityDestroyed)action()}
 }
 private fun toast(s:String)=Toast.makeText(this,s,Toast.LENGTH_SHORT).show()
 override fun onDestroy(){
  activityDestroyed=true
  connectionRequest++
  listingRequest++
  val client=ftp
  ftp=null
  if(client!=null){
   try{worker.execute{try{client.close()}catch(_:Exception){}}}catch(_:Exception){}
  }
  worker.shutdown()
  super.onDestroy()
 }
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
            require(!value.contains('\r') && !value.contains('\n')) { "Commande FTP invalide" }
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

        @Volatile private var lastReply = ""
        @Synchronized private fun pasv(): Socket {
            writer.write("PASV\r\n"); writer.flush()
            lastReply = readReply()
            expect(lastReply, 227)
            val n = Regex("(\\d{1,3}),(\\d{1,3}),(\\d{1,3}),(\\d{1,3}),(\\d{1,3}),(\\d{1,3})")
                .find(lastReply)?.groupValues?.drop(1)?.map { it.toInt() } ?: error("PASV invalide")
            if(n.any { it !in 0..255 }) error("Adresse PASV invalide")
            val dataPort=n[4]*256+n[5]
            if(dataPort !in 1..65535) error("Port PASV invalide")
            // Prefer the FTP control peer: some console FTP servers advertise a bad PASV IP.
            return Socket().apply {
                connect(InetSocketAddress(control.inetAddress, dataPort), 7000)
                soTimeout = 30000
            }
        }

        private fun listCurrentDirectory(): List<Entry> {
            val lines = pasv().use { data ->
                command("LIST", 125, 150)
                data.getInputStream().bufferedReader().use { it.readLines() }
            }
            expect(readReply(), 226, 250)
            return lines.mapNotNull { line ->
                val parts = line.trim().split(Regex("\\s+"), limit = 9)
                if (parts.size < 9) null else {
                    val name = parts[8]
                    if (name == "." || name == ".." || name.isBlank()) null
                    else Entry(name, parts[0].startsWith("d"))
                }
            }
        }

        @Synchronized fun list(directory: String): List<Entry> {
            command("CWD ${safeArgument(directory)}", 250)
            return listCurrentDirectory()
        }

        /**
         * Returns null only when SIZE confirms that the path is a file.
         * FTP 550 alone is ambiguous (missing path, access denied, or not a directory).
         */
        @Synchronized fun listOrNull(directory: String): List<Entry>? {
            val path = safeArgument(directory)
            val cwdReply = sendCommand("CWD $path")
            if (cwdReply.first == 250) return listCurrentDirectory()

            if (cwdReply.first == 550 || cwdReply.first == 450) {
                val sizeReply = sendCommand("SIZE $path")
                if (sizeReply.first == 213) return null
                error("Impossible de déterminer le type du chemin FTP : ${cwdReply.second}; SIZE : ${sizeReply.second}")
            }

            error(cwdReply.second)
        }

        @Synchronized fun download(remote: String, target: File, onProgress:(Long,Long)->Unit={_,_->}) {
            val total=try {
                val reply=sendCommand("SIZE ${safeArgument(remote)}")
                if(reply.first==213) reply.second.substringAfter(' ').trim().toLongOrNull()?:-1L else -1L
            } catch(_:Exception){-1L}
            target.parentFile?.let { if(!it.exists()&&!it.mkdirs()) error("Impossible de créer le dossier local") }
            val partial=File(target.parentFile, target.name + ".part")
            if(partial.exists() && !partial.delete()) error("Impossible de nettoyer le téléchargement précédent")
            try {
                pasv().use { data ->
                    command("RETR ${safeArgument(remote)}", 125, 150)
                    var transferred=0L
                    data.getInputStream().use { input ->
                        partial.outputStream().use { output ->
                            val buffer=ByteArray(64*1024)
                            while(true){
                                val count=input.read(buffer)
                                if(count<0)break
                                output.write(buffer,0,count)
                                transferred+=count
                                onProgress(transferred,total)
                            }
                            output.flush()
                        }
                    }
                    expect(readReply(), 226, 250)
                    onProgress(transferred,if(total>0)total else transferred)
                }
                if(target.exists() && !target.isFile) error("La destination existe mais n’est pas un fichier")
                val backup=File(target.parentFile, target.name + ".bak")
                if(backup.exists() && !backup.delete()) error("Impossible de nettoyer la sauvegarde précédente")
                val hadOriginal=target.exists()
                if(hadOriginal && !target.renameTo(backup)) error("Impossible de protéger le fichier existant")
                if(!partial.renameTo(target)) {
                    if(hadOriginal) backup.renameTo(target)
                    error("Impossible de finaliser le téléchargement")
                }
                if(hadOriginal) backup.delete()
            } catch(e:Exception) {
                partial.delete()
                throw e
            }
        }

        @Synchronized fun upload(source: File, remote: String, onProgress:(Long,Long)->Unit={_,_->}) {
            require(source.isFile && source.canRead()) { "Fichier local illisible : ${source.name}" }
            val total=source.length()
            var transferred=0L
            pasv().use { data ->
                command("STOR ${safeArgument(remote)}", 125, 150)
                source.inputStream().use { input ->
                    data.getOutputStream().use { output ->
                        val buffer=ByteArray(64*1024)
                        while(true){
                            val count=input.read(buffer)
                            if(count<0)break
                            output.write(buffer,0,count)
                            transferred+=count
                            onProgress(transferred,total)
                        }
                        output.flush()
                    }
                }
                expect(readReply(), 226, 250)
            }
            onProgress(transferred,total)
        }

        private fun safeArgument(value:String):String {
            require(!value.contains('\r') && !value.contains('\n')) { "Argument FTP invalide" }
            return value
        }

        @Synchronized fun makeDirectory(remote:String) {
            command("MKD ${safeArgument(remote)}", 257, 250)
        }

        // Delete relative to the containing directory for console FTP compatibility.
        @Synchronized fun delete(remote:String,onProgress:(String)->Unit={}) {
            val target=safeArgument(remote).trim()
            require(target.isNotBlank() && target != "/" && target != ".") { "Suppression de la racine interdite" }
            val normalized=target.trimEnd('/')
            val name=normalized.substringAfterLast('/')
            val parent=normalized.substringBeforeLast('/', "").ifBlank { "/" }
            require(name.isNotBlank() && name != "." && name != "..") { "Nom de fichier invalide" }
            command("CWD ${safeArgument(parent)}", 250)
            try {
                deleteCurrentEntry(name,onProgress)
            } finally {
                // A failed recursive delete may leave the server inside a child folder.
                // Restore the containing directory so the next FTP action starts predictably.
                try { command("CWD ${safeArgument(parent)}", 250) } catch (_: Exception) {}
            }
        }

        private fun deleteCurrentEntry(name:String,onProgress:(String)->Unit) {
            val safe=safeArgument(name)
            onProgress(name)
            val deleReply=sendCommand("DELE $safe")
            if(deleReply.first == 250) return
            if(deleReply.first != 550) error(deleReply.second)
            val directoryReply=sendCommand("CWD $safe")
            if(directoryReply.first != 250) error(directoryReply.second)
            val children=listCurrentDirectory()
            children.forEach { child -> deleteCurrentEntry(child.name,onProgress) }
            command("CWD ..", 250)
            command("RMD $safe", 250)
        }

        @Synchronized private fun sendCommand(value:String): Pair<Int,String> {
            require(value.none { it.code == 13 || it.code == 10 }) { "Commande FTP invalide" }
            writer.write(value)
            writer.write(13)
            writer.write(10)
            writer.flush()
            val reply=readReply()
            val code=reply.take(3).toIntOrNull() ?: error(reply)
            return code to reply
        }

        @Synchronized fun close() {
            try { command("QUIT", 221) } catch (_: Exception) {}
            try { control.close() } catch (_: Exception) {}
        }
    }
}
