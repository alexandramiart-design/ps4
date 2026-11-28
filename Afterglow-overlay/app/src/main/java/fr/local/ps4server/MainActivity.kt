package fr.local.ps4server

import android.app.Activity
import android.os.Bundle
import android.os.Build
import android.os.PowerManager
import android.net.Uri
import android.content.Intent
import android.content.ClipboardManager
import android.content.ClipData
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.widget.*
import java.net.Inet4Address
import java.net.NetworkInterface

class MainActivity : Activity() {
    private lateinit var status: TextView
    private lateinit var statusDot: TextView
    private lateinit var address: TextView
    private lateinit var toggle: TextView
    private lateinit var backgroundButton: TextView
    private var requestedRunning = false
    private val batteryRequestCode = 4201
    private val port = ServerService.PORT
    private val bg = Color.rgb(8,11,24)
    private val panel = Color.rgb(21,26,43)
    private val muted = Color.rgb(153,164,190)
    private val white = Color.rgb(243,245,255)
    private val purple = Color.rgb(167,139,250)
    private val green = Color.rgb(74,222,128)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUi()
        refresh()
    }

    private fun dp(v:Int) = (v * resources.displayMetrics.density).toInt()
    private fun rounded(c:Int,r:Float=22f,stroke:Int=0) = GradientDrawable().apply {
        setColor(c)
        cornerRadius=r*resources.displayMetrics.density
        if(stroke!=0) setStroke(dp(1),stroke)
    }
    private fun gradient() = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
        intArrayOf(Color.rgb(139,92,246),Color.rgb(37,99,235))).apply { cornerRadius=dp(18).toFloat() }
    private fun label(v:String,s:Float,c:Int=white,b:Boolean=false) = TextView(this).apply {
        text=v
        textSize=s
        setTextColor(c)
        if(b) setTypeface(typeface,Typeface.BOLD)
        includeFontPadding=true
    }

    private fun buildUi() {
        val scroll=ScrollView(this).apply { setBackgroundColor(bg); isFillViewport=true }
        val root=LinearLayout(this).apply {
            orientation=LinearLayout.VERTICAL
            setPadding(dp(22),dp(28),dp(22),dp(24))
            setBackgroundColor(bg)
        }
        scroll.addView(root)

        val brand=LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL; gravity=Gravity.CENTER_VERTICAL }
        val logo=ImageView(this).apply {
            setImageResource(R.drawable.afterglow_icon)
            scaleType=ImageView.ScaleType.CENTER_CROP
            background=rounded(panel,18f)
            clipToOutline=true
        }
        brand.addView(logo,LinearLayout.LayoutParams(dp(62),dp(62)))
        val brandText=LinearLayout(this).apply {
            orientation=LinearLayout.VERTICAL
            setPadding(dp(14),0,0,0)
            addView(label("AFTERGLOW",24f,white,true))
            addView(label("PS4 LOCAL HOST  •  FIRMWARE 12.00–14.02",10f,muted,true))
        }
        brand.addView(brandText)
        root.addView(brand)
        root.addView(label("Ton serveur PS4,\ndirectement depuis ton téléphone.",16f,muted).apply {
            setPadding(0,dp(25),0,dp(22))
        })

        val card=LinearLayout(this).apply {
            orientation=LinearLayout.VERTICAL
            setPadding(dp(20),dp(19),dp(20),dp(19))
            background=rounded(panel,22f,Color.rgb(45,51,76))
        }
        val line=LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL; gravity=Gravity.CENTER_VERTICAL }
        statusDot=label("●",16f,Color.rgb(251,191,36),true)
        line.addView(statusDot)
        status=label("Serveur arrêté",18f,white,true).apply { setPadding(dp(9),0,0,0) }
        line.addView(status)
        card.addView(line)
        card.addView(label("ÉTAT DU SERVEUR",10f,muted,true).apply { setPadding(0,dp(4),0,dp(15)) })
        card.addView(label("ADRESSE À OUVRIR SUR LA PS4",10f,muted,true))
        address=label(serverUrl(),15f,white,true).apply {
            setPadding(0,dp(8),0,dp(15))
            typeface=Typeface.MONOSPACE
        }
        card.addView(address)
        root.addView(card)

        toggle=label("▶   DÉMARRER LE SERVEUR",14f,Color.WHITE,true).apply {
            gravity=Gravity.CENTER
            background=gradient()
            setPadding(dp(16),dp(18),dp(16),dp(18))
            setOnClickListener { toggleServer() }
        }
        root.addView(toggle,LinearLayout.LayoutParams(-1,dp(58)).apply { topMargin=dp(18) })

        val copy=label("▣   COPIER L’ADRESSE",13f,white,true).apply {
            gravity=Gravity.CENTER
            background=rounded(Color.rgb(30,37,59),18f,Color.rgb(61,70,102))
            setPadding(dp(16),dp(16),dp(16),dp(16))
            setOnClickListener {
                val u=serverUrl()
                if(!u.startsWith("http://")) {
                    Toast.makeText(this@MainActivity,"Connecte le téléphone au Wi-Fi pour obtenir son adresse IP.",Toast.LENGTH_LONG).show()
                    return@setOnClickListener
                }
                val cb=getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
                cb.setPrimaryClip(ClipData.newPlainText("Adresse Afterglow",u))
                Toast.makeText(this@MainActivity,"Adresse copiée !",Toast.LENGTH_SHORT).show()
            }
        }
        root.addView(copy,LinearLayout.LayoutParams(-1,dp(54)).apply { topMargin=dp(11) })

        val ftpButton=label("▤   EXPLORATEUR FTP DE LA PS4",13f,white,true).apply {
            gravity=Gravity.CENTER
            background=rounded(Color.rgb(30,37,59),18f,Color.rgb(61,70,102))
            setPadding(dp(16),dp(16),dp(16),dp(16))
            setOnClickListener { startActivity(Intent(this@MainActivity,FtpExplorerActivity::class.java)) }
        }
        root.addView(ftpButton,LinearLayout.LayoutParams(-1,dp(54)).apply { topMargin=dp(11) })

        backgroundButton=label("⚡  AUTORISER LE FONCTIONNEMENT EN ARRIÈRE-PLAN",12f,white,true).apply {
            gravity=Gravity.CENTER
            background=rounded(Color.rgb(30,37,59),18f,Color.rgb(61,70,102))
            setPadding(dp(12),dp(15),dp(12),dp(15))
            setOnClickListener { requestBackgroundExemption() }
        }
        root.addView(backgroundButton,LinearLayout.LayoutParams(-1,-2).apply { topMargin=dp(11) })

        val settings=label("RÉGLAGES DE L’APPLICATION",11f,purple,true).apply {
            gravity=Gravity.CENTER
            setPadding(dp(12),dp(14),dp(12),dp(14))
            setOnClickListener { openAppSettings() }
        }
        root.addView(settings,LinearLayout.LayoutParams(-1,-2))

        val info=LinearLayout(this).apply {
            orientation=LinearLayout.VERTICAL
            setPadding(dp(18),dp(16),dp(18),dp(16))
            background=rounded(Color.rgb(15,20,36),18f)
        }
        info.addView(label("COMMENT SE CONNECTER",11f,purple,true))
        info.addView(label(
            "1. Connecte ton téléphone et ta PS4 au même Wi-Fi.\n2. Démarre le serveur Afterglow.\n3. Ouvre l’adresse affichée dans le navigateur de la PS4.",
            12f,muted
        ).apply { setLineSpacing(dp(4).toFloat(),1f); setPadding(0,dp(10),0,0) })
        root.addView(info,LinearLayout.LayoutParams(-1,-2).apply { topMargin=dp(22) })
        root.addView(label("AFTERGLOW  •  HÉBERGEMENT LOCAL",10f,Color.rgb(93,104,133)).apply {
            gravity=Gravity.CENTER
            setPadding(0,dp(25),0,0)
        })
        setContentView(scroll)
    }

    private fun toggleServer() {
        if(requestedRunning) {
            try {
                startService(Intent(this,ServerService::class.java).setAction(ServerService.ACTION_STOP))
                requestedRunning=false
                refresh()
                Toast.makeText(this,"Arrêt du serveur demandé",Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(this,"Impossible d’arrêter le serveur : ${e.localizedMessage ?: "erreur"}",Toast.LENGTH_LONG).show()
            }
        } else {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !isIgnoringBatteryOptimizations()) {
                requestBackgroundExemption()
                return
            }
            startLocalServer()
        }
    }

    private fun isIgnoringBatteryOptimizations(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return true
        val power = getSystemService(POWER_SERVICE) as PowerManager
        return power.isIgnoringBatteryOptimizations(packageName)
    }

    private fun requestBackgroundExemption() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M || isIgnoringBatteryOptimizations()) {
            Toast.makeText(this,"Optimisations batterie déjà désactivées pour Afterglow",Toast.LENGTH_SHORT).show()
            return
        }
        try {
            val intent = Intent(android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
                .setData(Uri.parse("package:$packageName"))
            startActivityForResult(intent,batteryRequestCode)
        } catch (_: Exception) {
            openAppSettings()
            Toast.makeText(this,"Dans Batterie, autorise Afterglow à fonctionner sans restriction",Toast.LENGTH_LONG).show()
        }
    }

    @Deprecated("Deprecated by Android; retained for compatibility with the project's activity setup")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode,resultCode,data)
        if (requestCode == batteryRequestCode) {
            if (isIgnoringBatteryOptimizations()) {
                Toast.makeText(this,"Optimisations batterie ignorées pour Afterglow",Toast.LENGTH_SHORT).show()
                startLocalServer()
            } else {
                Toast.makeText(this,"Autorise Afterglow sans restriction batterie, puis appuie sur DÉMARRER.",Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun openAppSettings() {
        try {
            startActivity(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                .setData(Uri.parse("package:$packageName")))
        } catch (_: Exception) {
            Toast.makeText(this,"Ouvre les paramètres Android > Applications > Afterglow",Toast.LENGTH_LONG).show()
        }
    }

    private fun startLocalServer() {
        try {
            val intent=Intent(this,ServerService::class.java).setAction(ServerService.ACTION_START)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(intent) else startService(intent)
            requestedRunning=true
            refresh()
            Toast.makeText(this,"Démarrage du serveur Afterglow…",Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            requestedRunning=false
            refresh()
            Toast.makeText(this,"Démarrage impossible : ${e.localizedMessage ?: e.javaClass.simpleName}",Toast.LENGTH_LONG).show()
        }
    }

    override fun onResume() {
        super.onResume()
        if (::status.isInitialized) {
            requestedRunning = getSharedPreferences("afterglow", MODE_PRIVATE)
                .getBoolean("server_running", false)
            refresh()
        }
    }

    private fun refresh() {
        if(!::status.isInitialized) return
        val running = getSharedPreferences("afterglow", MODE_PRIVATE)
            .getBoolean("server_running", requestedRunning)
        requestedRunning = running
        status.text=if(running) "Serveur actif" else "Serveur arrêté"
        statusDot.setTextColor(if(running) green else Color.rgb(251,191,36))
        address.text=serverUrl()
        toggle.text=if(running) "■   ARRÊTER LE SERVEUR" else "▶   DÉMARRER LE SERVEUR"
        toggle.background=if(running) rounded(Color.rgb(119,42,72),18f) else gradient()
        backgroundButton.visibility=if(isIgnoringBatteryOptimizations()) android.view.View.GONE else android.view.View.VISIBLE
    }

    private fun serverUrl(): String {
        val ip=localIp() ?: return "Adresse IP indisponible"
        return "http://$ip:$port/"
    }

    // Prefer the IPv4 address assigned to the active Wi-Fi connection.
    @Suppress("DEPRECATION")
    private fun localIp(): String? {
        try {
            val wifi = applicationContext.getSystemService(WIFI_SERVICE) as android.net.wifi.WifiManager
            val ip = wifi.connectionInfo?.ipAddress ?: 0
            if (ip != 0) {
                val wifiAddress = listOf(
                    ip and 0xff,
                    (ip shr 8) and 0xff,
                    (ip shr 16) and 0xff,
                    (ip shr 24) and 0xff
                ).joinToString(".")
                if (wifiAddress != "0.0.0.0") return wifiAddress
            }
        } catch (_: Exception) {}

        // Fallback for devices that do not expose the Wi-Fi address above.
        return try {
            val interfaces = NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
            val addresses = interfaces
                .filter { it.isUp && !it.isLoopback && !it.name.startsWith("tun") && !it.name.startsWith("rmnet") }
                .sortedBy { if (it.name.startsWith("wlan") || it.name.startsWith("wifi")) 0 else 1 }
                .flatMap { it.inetAddresses.toList() }
            addresses.firstOrNull {
                it is Inet4Address && !it.isLoopbackAddress && it.isSiteLocalAddress
            }?.hostAddress
        } catch (_: Exception) {
            null
        }
    }
}
