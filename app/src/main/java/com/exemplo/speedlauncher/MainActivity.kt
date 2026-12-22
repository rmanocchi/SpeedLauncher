package com.exemplo.speedlauncher

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private lateinit var campoLimite: EditText
    private lateinit var campoParadoKmh: EditText
    private lateinit var campoParadoSeg: EditText
    private lateinit var campoPacote: EditText

    private val pedirBasicas = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { pedirBackground() }

    private val pedirBg = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { pedirOverlay() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val cfg = Config.carregar(this)
        val d = resources.displayMetrics.density
        val pad = (16 * d).toInt()

        val raiz = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
        }

        fun rotulo(t: String) = TextView(this).apply {
            text = t
            setPadding(0, pad, 0, 0)
        }

        fun campo(valor: String, numerico: Boolean) = EditText(this).apply {
            setText(valor)
            if (numerico) inputType = InputType.TYPE_CLASS_NUMBER
        }

        val titulo = TextView(this).apply {
            text = "SpeedLauncher"
            textSize = 22f
        }

        campoLimite = campo(cfg.limiteKmh.toInt().toString(), true)
        campoParadoKmh = campo(cfg.paradoKmh.toInt().toString(), true)
        campoParadoSeg = campo(cfg.paradoSeg.toString(), true)
        campoPacote = campo(cfg.pacote, false)

        val botaoSalvar = Button(this).apply {
            text = "Salvar e iniciar monitoramento"
            setOnClickListener {
                if (salvar()) pedirPermissoes()
            }
        }

        val botaoPadrao = Button(this).apply {
            text = "Restaurar padrões"
            setOnClickListener {
                campoLimite.setText(Config.PADRAO_LIMITE.toString())
                campoParadoKmh.setText(Config.PADRAO_PARADO_KMH.toString())
                campoParadoSeg.setText(Config.PADRAO_PARADO_SEG.toString())
                campoPacote.setText(Config.PADRAO_PACOTE)
            }
        }

        raiz.addView(titulo)
        raiz.addView(rotulo("Abrir o Radarbot acima de (km/h)"))
        raiz.addView(campoLimite)
        raiz.addView(rotulo("Considerar parado abaixo de (km/h)"))
        raiz.addView(campoParadoKmh)
        raiz.addView(rotulo("Fechar o Radarbot após parado por (segundos)"))
        raiz.addView(campoParadoSeg)
        raiz.addView(rotulo("Pacote do Radarbot"))
        raiz.addView(campoPacote)
        raiz.addView(botaoSalvar)
        raiz.addView(botaoPadrao)

        val rolagem = ScrollView(this)
        rolagem.addView(raiz)
        setContentView(rolagem)
    }

    private fun erro(msg: String): Boolean {
        Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
        return false
    }

    private fun salvar(): Boolean {
        val limite = campoLimite.text.toString().trim().toIntOrNull()
        val paradoKmh = campoParadoKmh.text.toString().trim().toIntOrNull()
        val paradoSeg = campoParadoSeg.text.toString().trim().toIntOrNull()
        val pacote = campoPacote.text.toString().trim()

        if (limite == null || limite !in 10..200) {
            return erro("A velocidade de abertura deve ficar entre 10 e 200 km/h")
        }
        if (paradoKmh == null || paradoKmh !in 1..20) {
            return erro("A velocidade de parado deve ficar entre 1 e 20 km/h")
        }
        if (paradoSeg == null || paradoSeg !in 10..3600) {
            return erro("O tempo parado deve ficar entre 10 e 3600 segundos")
        }
        if (pacote.isEmpty()) {
            return erro("Informe o pacote do Radarbot")
        }

        Config.salvar(this, limite, paradoKmh, paradoSeg, pacote)
        Toast.makeText(this, "Ajustes salvos", Toast.LENGTH_SHORT).show()
        return true
    }

    private fun pedirPermissoes() {
        val perms = mutableListOf(Manifest.permission.ACCESS_FINE_LOCATION)
        if (Build.VERSION.SDK_INT >= 33) {
            perms += Manifest.permission.POST_NOTIFICATIONS
        }
        pedirBasicas.launch(perms.toTypedArray())
    }

    private fun pedirBackground() {
        if (Build.VERSION.SDK_INT >= 29) {
            pedirBg.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
        } else {
            pedirOverlay()
        }
    }

    private fun pedirOverlay() {
        if (!Settings.canDrawOverlays(this)) {
            startActivity(
                Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
            )
        }
        ContextCompat.startForegroundService(
            this, Intent(this, SpeedService::class.java)
        )
    }
}
