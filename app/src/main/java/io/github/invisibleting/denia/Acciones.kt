package io.github.invisibleting.denia

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Acciones comunes sobre fotos y videos: eliminar, recuperar, favoritos, compartir, abrir con, usar como fondo. */
class Acciones internal constructor(
    private val ctx: Context,
    private val scope: CoroutineScope,
    private val lanzar: (IntentSender, (Boolean) -> Unit) -> Unit,
) {
    /** Elimina según el ajuste: a la papelera (recuperable) o para siempre. */
    fun eliminar(medios: List<Medio>, paraSiempre: Boolean = !Prefs.usarPapelera, alTerminar: (Boolean) -> Unit = {}) {
        if (medios.isEmpty()) return
        val s = if (paraSiempre) Cambios.borrar(ctx, medios) else Cambios.papelera(ctx, medios)
        if (s != null) lanzar(s, alTerminar)
        else scope.launch {
            val n = Cambios.borrarDirecto(ctx, medios)
            Galeria.cargar(ctx)
            alTerminar(n > 0)
        }
    }

    fun recuperar(medios: List<Medio>, alTerminar: (Boolean) -> Unit = {}) {
        val s = Cambios.papelera(ctx, medios, enviar = false) ?: return
        lanzar(s, alTerminar)
    }

    fun borrarParaSiempre(medios: List<Medio>, alTerminar: (Boolean) -> Unit = {}) = eliminar(medios, true, alTerminar)

    fun favorito(medios: List<Medio>, valor: Boolean, alTerminar: (Boolean) -> Unit = {}) {
        val s = Cambios.favorito(ctx, medios, valor)
        if (s == null) { aviso("Los favoritos necesitan Android 11 o más"); return }
        lanzar(s, alTerminar)
    }

    fun compartir(medios: List<Medio>) {
        if (medios.isEmpty()) return
        val tipo = when {
            medios.all { !it.esVideo } -> "image/*"
            medios.all { it.esVideo } -> "video/*"
            else -> "*/*"
        }
        val i = if (medios.size == 1) Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, medios[0].uri)
        else Intent(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList<Uri>(medios.map { it.uri }))
        i.type = tipo
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        abrir(Intent.createChooser(i, "Compartir"))
    }

    fun abrirCon(m: Medio) {
        val i = Intent(Intent.ACTION_VIEW).setDataAndType(m.uri, m.mime).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        abrir(Intent.createChooser(i, "Abrir con"))
    }

    fun usarComo(m: Medio) {
        val i = Intent(Intent.ACTION_ATTACH_DATA).setDataAndType(m.uri, m.mime)
            .putExtra("mimeType", m.mime).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        abrir(Intent.createChooser(i, "Usar como"))
    }

    fun reproducir(m: Medio, lista: List<Medio> = listOf(m)) {
        val videos = lista.filter { it.esVideo }
        Reproductor.cola = videos.ifEmpty { listOf(m) }
        abrir(Intent(ctx, ReproductorActivity::class.java).setData(m.uri).putExtra(ReproductorActivity.DESDE_GALERIA, true))
    }

    private fun abrir(i: Intent) {
        try {
            if (ctx !is Activity) i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            ctx.startActivity(i)
        } catch (_: ActivityNotFoundException) { aviso("No hay ninguna app para eso") }
    }

    fun aviso(t: String) = Toast.makeText(ctx, t, Toast.LENGTH_SHORT).show()
}

@Composable
fun rememberAcciones(): Acciones {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var alVolver by remember { mutableStateOf<((Boolean) -> Unit)?>(null) }
    val lanzador = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { r ->
        val ok = r.resultCode == Activity.RESULT_OK
        val cb = alVolver
        alVolver = null
        scope.launch { Galeria.cargar(ctx); cb?.invoke(ok) }
    }
    return remember(ctx) {
        Acciones(ctx, scope) { s, cb ->
            alVolver = cb
            lanzador.launch(IntentSenderRequest.Builder(s).build())
        }
    }
}
