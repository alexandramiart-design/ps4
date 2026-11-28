package fr.local.ps4server

import android.app.Activity
import android.os.Environment
import android.provider.Settings
import android.os.Bundle
import android.content.Intent
import android.net.Uri
import android.graphics.Color
import android.view.Gravity
import android.widget.*
import java.io.*
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.Executors

class FtpExplorerActivity : Activity() {
    private val worker = Executors.newSingleThreadExecutor()
    private var ftp: FtpClient? = null
    private lateinit var host: EditText
    private lateinit var port: EditText
    private lateinit var user: EditText
    private lateinit var pass: EditText
    private lateinit var path: EditText
    private lateinit var status: TextView
    private lateinit var listing: LinearLayout
    private var sortMode = "Nom"
    private lateinit var phoneAccess: Button
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private val dark = Color.rgb(8, 11, 24)
    private val card = Color.rgb(21, 26, 43)
    private val purple = Color.rgb(167, 139, 250)
    private val white = Color.rgb(243, 245, 255)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val scroll = ScrollView(this).apply { setBackgroundColor(dark) }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 28, 24, 24)
        }
        scroll.addView(root)
        root.addView(TextView(this).apply {
            text = "AFTERGLOW  /  FTP"
            textSize = 23f
            setTextColor(white)
            setTypeface(null, android.graphics.Typeface.BOLD)
        })
        root.addView(TextView(this).apply {
            text = "Explore les fichiers de ta PS4"
            textSize = 13f
            setTextColor(Color.LTGRAY)
            setPadding(0, 6, 0, 18)
        })
        val prefs = getSharedPreferences("ftp_settings", MODE_PRIVATE)
        host = field("Adresse IP de la PS4", prefs.getString("host", "") ?: "")
        port = field("Port FTP", prefs.getString("port", "2121") ?: "2121")
        user = field("Utilisateur", prefs.getString("user", "anonymous") ?: "anonymous")
        pass = field("Mot de passe", prefs.getString("pass", "") ?: "")
        pass.inputType = 129
        listOf(host, port, user, pass).forEach { root.addView(it) }
        val connect = button("SE CONNECTER")
        root.addView(connect)
        connect.setOnClickListener { connect() }

        phoneAccess = button("▣  AUTORISER L’ACCÈS AUX FICHIERS")
        root.addView(phoneAccess)
        phoneAccess.setOnClickListener { requestStorageAccess() }
        updateStorageAccessVisibility()

        val sort = Spinner(this)
        sort.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item,
            listOf("Trier : nom", "Trier : dossiers d’abord", "Trier : type"))
        root.addView(sort)
        sort.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) {}
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: android.view.View?, position: Int, id: Long) {
                sortMode = when(position) { 1 -> "Dossiers"; 2 -> "Type"; else -> "Nom" }
                if (ftp != null) listDirectory()
            }
        }

        path = field("Dossier distant", "/")
        root.addView(path)
        val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val refresh = button("ACTUALISER")
        val upload = button("ENVOYER UN FICHIER")
        actions.addView(refresh, LinearLayout.LayoutParams(0, -2, 1f))
        actions.addView(upload, LinearLayout.LayoutParams(0, -2, 1f))
        root.addView(actions)
        refresh.setOnClickListener { listDirectory() }
        upload.setOnClickListener {
            if (ftp == null) { message("Connecte-toi d'abord"); return@setOnClickListener }
            startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                type = "*/*"
                addCategory(Intent.CATEGORY_OPENABLE)
            }, 501)
        }
        status = TextView(this).apply {
            text = "Non connecté"
            textSize = 13f
            setTextColor(purple)
            setPadding(0, 16, 0, 12)
        }
        root.addView(status)
        listing = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(10), dp(10), dp(10), dp(10))
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(Color.rgb(15, 20, 36))
                cornerRadius = dp(14).toFloat()
                setStroke(dp(1), Color.rgb(45, 51, 76))
            }
        }
        root.addView(listing)
        setContentView(scroll)
    }

    private fun field(hintText: String, value: String): EditText = EditText(this).apply {
        hint = hintText
        setText(value)
        setTextColor(white)
        setHintTextColor(Color.GRAY)
        textSize = 14f
        setSingleLine(true)
        setPadding(dp(12), dp(10), dp(12), dp(10))
        background = android.graphics.drawable.GradientDrawable().apply {
            setColor(Color.rgb(15, 20, 36))
            cornerRadius = dp(12).toFloat()
            setStroke(dp(1), Color.rgb(61, 70, 102))
        }
    }

    private fun button(textValue: String): Button = Button(this).apply {
        text = textValue
        textSize = 12f
        isAllCaps = false
        setTextColor(white)
        background = android.graphics.drawable.GradientDrawable(
            android.graphics.drawable.GradientDrawable.Orientation.LEFT_RIGHT,
            intArrayOf(Color.rgb(49, 46, 129), Color.rgb(91, 33, 182))
        ).apply { cornerRadius = dp(14).toFloat() }
        stateListAnimator = null
    }

    private fun connect() {
        val h = host.text.toString().trim()
        val p = port.text.toString().toIntOrNull() ?: 2121
        val u = user.text.toString()
        val pw = pass.text.toString()
        if (h.isBlank() || p !in 1..65535) { message("Adresse ou port invalide"); return }
        getSharedPreferences("ftp_settings", MODE_PRIVATE).edit()
            .putString("host", h).putString("port", p.toString())
            .putString("user", u).putString("pass", pw).apply()
        status.text = "Connexion en cours…"
        worker.execute {
            try {
                ftp?.close()
                val client = FtpClient(h, p, u, pw)
                ftp = client
                runOnUiThread {
                    status.text = "Connecté à $h:$p"
                    listDirectory()
                }
            } catch (e: Exception) {
                ftp = null
                runOnUiThread { status.text = "Échec : ${e.message ?: "connexion impossible"}" }
            }
        }
    }

    private fun listDirectory() {
        val client = ftp ?: run { message("Connecte-toi d'abord"); return }
        val dir = path.text.toString().ifBlank { "/" }
        status.text = "Lecture du dossier…"
        worker.execute {
            try {
                val entries = client.list(dir).let { items ->
                    when (sortMode) {
                        "Dossiers" -> items.sortedWith(compareByDescending<Entry> { it.directory }.thenBy { it.name.lowercase() })
                        "Type" -> items.sortedBy { it.name.substringAfterLast('.', "").lowercase() }
                        else -> items.sortedBy { it.name.lowercase() }
                    }
                }
                runOnUiThread {
                    status.text = "${entries.size} élément(s) — $dir"
                    listing.removeAllViews()
                    entries.forEach { entry ->
                        val item = TextView(this).apply {
                            text = (if (entry.directory) "📁  " else "📄  ") + entry.name
                            textSize = 14f
                            setTextColor(white)
                            setPadding(10, 13, 10, 13)
                        }
                        item.setOnClickListener {
                            if (entry.directory) {
                                val current = path.text.toString().trimEnd('/')
                                path.setText(if (entry.name == "..") {
                                    current.substringBeforeLast('/', "").ifBlank { "/" }
                                } else if (current.isBlank()) "/${entry.name}" else "$current/${entry.name}")
                                listDirectory()
                            } else download(entry.name)
                        }
                        listing.addView(item)
                        val divider = android.view.View(this).apply {
                            setBackgroundColor(Color.rgb(48, 54, 75))
                        }
                        listing.addView(divider, LinearLayout.LayoutParams(-1, 1))
                    }
                }
            } catch (e: Exception) {
                runOnUiThread { status.text = "Erreur FTP : ${e.message}" }
            }
        }
    }

    private fun download(name: String) {
        val client = ftp ?: return
        val remote = path.text.toString().trimEnd('/') + "/" + name
        status.text = "Téléchargement de $name…"
        worker.execute {
            try {
                val dir = getExternalFilesDir("Downloads") ?: filesDir
                val safeName = name.substringAfterLast('/').ifBlank { "download.bin" }
                val file = File(dir, safeName)
                client.download(remote, file)
                runOnUiThread { status.text = "Téléchargé : ${file.absolutePath}" }
            } catch (e: Exception) {
                runOnUiThread { status.text = "Téléchargement impossible : ${e.message}" }
            }
        }
    }

    @Deprecated("Deprecated Android result API retained for compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 501 && resultCode == RESULT_OK) {
            val uri = data?.data ?: return
            val client = ftp ?: return
            status.text = "Envoi en cours…"
            worker.execute {
                try {
                    val name = queryName(uri)
                    val temp = File(cacheDir, "ftp_upload_${System.currentTimeMillis()}")
                    contentResolver.openInputStream(uri).use { input ->
                        requireNotNull(input) { "Fichier source inaccessible" }
                        temp.outputStream().use { output -> input.copyTo(output) }
                    }
                    val remote = path.text.toString().trimEnd('/') + "/" + name
                    client.upload(temp, remote)
                    temp.delete()
                    runOnUiThread {
                        status.text = "Envoyé : $name"
                        listDirectory()
                    }
                } catch (e: Exception) {
                    runOnUiThread { status.text = "Envoi impossible : ${e.message}" }
                }
            }
        }
    }

    private fun queryName(uri: Uri): String {
        val cursor = contentResolver.query(uri, null, null, null, null)
        cursor?.use {
            val index = it.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
            if (it.moveToFirst() && index >= 0) return it.getString(index)
        }
        return "upload.bin"
    }

    override fun onResume() {
        super.onResume()
        if (::phoneAccess.isInitialized) updateStorageAccessVisibility()
    }

    private fun updateStorageAccessVisibility() {
        val granted = android.os.Build.VERSION.SDK_INT >= 30 && Environment.isExternalStorageManager()
        phoneAccess.visibility = if (granted) android.view.View.GONE else android.view.View.VISIBLE
    }

    private fun requestStorageAccess() {
        if (android.os.Build.VERSION.SDK_INT >= 30) {
            if (Environment.isExternalStorageManager()) {
                updateStorageAccessVisibility()
                return
            }
            try {
                startActivity(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                    Uri.parse("package:$packageName")))
            } catch (_: Exception) {
                startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
            }
        } else {
            message("Choisis les fichiers avec le sélecteur Android")
        }
    }

    private fun message(text: String) = Toast.makeText(this, text, Toast.LENGTH_SHORT).show()

    override fun onDestroy() {
        worker.execute { try { ftp?.close() } catch (_: Exception) {} }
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
