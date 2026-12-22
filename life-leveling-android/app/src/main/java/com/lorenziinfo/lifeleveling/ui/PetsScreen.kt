package com.lorenziinfo.lifeleveling.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.lorenziinfo.lifeleveling.data.Game
import com.lorenziinfo.lifeleveling.data.Pet
import com.lorenziinfo.lifeleveling.data.PetCareTemplate
import com.lorenziinfo.lifeleveling.data.PetSpecies
import com.lorenziinfo.lifeleveling.data.addPetCare
import com.lorenziinfo.lifeleveling.data.addVaccine
import com.lorenziinfo.lifeleveling.data.deletePet
import com.lorenziinfo.lifeleveling.data.deleteVaccine
import com.lorenziinfo.lifeleveling.data.dueVaccines
import com.lorenziinfo.lifeleveling.data.petAgeText
import com.lorenziinfo.lifeleveling.data.petBondLevel
import com.lorenziinfo.lifeleveling.data.petBondTitle
import com.lorenziinfo.lifeleveling.data.petCareFor
import com.lorenziinfo.lifeleveling.data.petPhotoChanged
import com.lorenziinfo.lifeleveling.data.petPhotoFile
import com.lorenziinfo.lifeleveling.data.petPhotoOriginalFile
import com.lorenziinfo.lifeleveling.data.savePet
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate

/** Pets: companheiros do Jogador, com ficha, foto, saúde, vacinas e quests de cuidado. */
@Composable
fun PetsScreen() {
    val d = Game.data
    var editing by remember { mutableStateOf<Pet?>(null) }
    var careFor by remember { mutableStateOf<Pet?>(null) }
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        SystemPanel(title = "COMPANHEIROS", accent = Sys.Gold) {
            if (d.pets.isEmpty()) {
                SectionHint(
                    "Cadastre seus pets como companheiros da party: ficha, foto, plano de saúde, vacinas e lembretes. " +
                        "Cada cuidado feito (comida, água, caixa de areia...) vira XP para você e aumenta o vínculo com ele."
                )
            }
            SysButton("+ Novo companheiro", Modifier.fillMaxWidth(), color = Sys.Gold, filled = true) {
                editing = Pet(0, "")
            }
        }
        d.pets.forEach { p -> PetCard(p, onEdit = { editing = p }, onCare = { careFor = p }) }
        Spacer(Modifier.height(80.dp))
    }
    editing?.let { p ->
        PetDialog(p, onDismiss = { editing = null }, onCreated = { created -> careFor = created })
    }
    careFor?.let { p -> PetCareDialog(p, onDismiss = { careFor = null }) }
}

@Composable
private fun PetCard(p: Pet, onEdit: () -> Unit, onCare: () -> Unit) {
    var addingVaccine by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var photoMenu by remember { mutableStateOf(false) }
    val photo = remember(p.id, p.photoVersion) { loadBitmap(Game.petPhotoFile(p.id)) }
    val quests = Game.data.quests.filter { it.petId == p.id }

    SystemPanel(title = p.name.uppercase(), accent = Sys.Gold) {
        Row(verticalAlignment = Alignment.Top) {
            PhotoFrame(photo, p.species.icon, Sys.Gold, 84.dp) { photoMenu = true }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                IconText(p.species.icon, listOf(p.species.label, p.breed).filter { it.isNotBlank() }.joinToString(" · "), Sys.Text, size = 18.dp, glow = Sys.Gold)
                val info = listOf(
                    Game.petAgeText(p), p.sex,
                    if (p.weightKg > 0) "%.1f kg".format(p.weightKg).replace('.', ',') else "",
                    if (p.neutered) "castrado(a)" else ""
                ).filter { it.isNotBlank() }
                if (info.isNotEmpty()) Text(info.joinToString(" · "), color = Sys.Muted, fontSize = 12.sp)
                Spacer(Modifier.height(6.dp))
                Text("VÍNCULO Nv ${petBondLevel(p)} · ${petBondTitle(p)}", color = Sys.Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                SystemBar((p.bond % 10) / 10f, Sys.Gold)
                Text("${p.bond} cuidado(s) feitos", color = Sys.Muted, fontSize = 11.sp)
            }
        }

        // Saúde
        val due = Game.dueVaccines(p)
        due.forEach { (v, left) ->
            Text(
                when {
                    left < 0 -> "⚠ ${v.name}: atrasada há ${-left} dia(s)"
                    left == 0 -> "⚠ ${v.name}: é hoje"
                    else -> "${v.name}: em $left dia(s)"
                },
                color = if (left <= 0) Sys.Red else Sys.Orange, fontSize = 13.sp, fontWeight = FontWeight.Bold
            )
        }
        SystemDivider("SAÚDE", Sys.Gold)
        if (p.insurance.isNotBlank()) IconText("plano", "Plano: ${p.insurance}", Sys.Text, size = 16.dp, glow = Sys.Green, bold = false)
        if (p.insuranceNotes.isNotBlank()) Text(p.insuranceNotes, color = Sys.Muted, fontSize = 12.sp)
        if (p.vet.isNotBlank() || p.vetPhone.isNotBlank()) IconText("vet", listOf(p.vet, p.vetPhone).filter { it.isNotBlank() }.joinToString(" · "), Sys.Text, size = 16.dp, bold = false)
        if (p.microchip.isNotBlank()) IconText("chip", "Microchip: ${p.microchip}", Sys.Text, size = 16.dp, bold = false)
        if (p.notes.isNotBlank()) Text(p.notes, color = Sys.Muted, fontSize = 12.sp)

        Text("Vacinas e remédios", color = Sys.Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
        if (p.vaccines.isEmpty()) SectionHint("Nenhuma registrada. Registre a última dose e a próxima: o app avisa quando estiver perto.")
        p.vaccines.take(8).forEach { v ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 2.dp)) {
                SysIcon("vacina", size = 16.dp)
                Spacer(Modifier.width(6.dp))
                Column(Modifier.weight(1f)) {
                    Text(v.name, color = Sys.Text, fontSize = 13.sp)
                    Text(
                        "tomou ${fmtDateBr(v.date)}" + (v.nextDate?.let { " · próxima ${fmtDateBr(it)}" } ?: ""),
                        color = Sys.Muted, fontSize = 11.sp
                    )
                }
                SmallSquareButton("✕", color = Sys.Muted) { Game.deleteVaccine(p.id, v.id) }
            }
        }
        SysButton("+ Vacina ou remédio", Modifier.fillMaxWidth(), color = Sys.Green) { addingVaccine = true }

        SystemDivider("CUIDADOS", Sys.Gold)
        Text(
            if (quests.isEmpty()) "Nenhum cuidado virou quest ainda." else quests.joinToString(" · ") { it.title.substringBefore(" (") },
            color = Sys.Muted, fontSize = 12.sp
        )
        SysButton("Cuidados (quests)", Modifier.fillMaxWidth(), color = Sys.Gold) { onCare() }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SysButton("✎ Editar ficha", Modifier.weight(1f)) { onEdit() }
            SysButton("Apagar", Modifier.weight(1f), color = Sys.Red) { confirmDelete = true }
        }
    }

    if (photoMenu) {
        var shown by remember { mutableStateOf(photo) }
        AlertDialog(
            onDismissRequest = { photoMenu = false },
            containerColor = Sys.PanelDark,
            title = { Text("Foto de ${p.name}", color = Sys.Gold) },
            text = {
                PhotoEditor(shown, loadBitmap(Game.petPhotoOriginalFile(p.id)), p.species.icon, Sys.Gold, onChange = { bmp, orig ->
                    shown = bmp
                    storePetPhoto(p.id, bmp, orig)
                })
            },
            confirmButton = { TextButton(onClick = { photoMenu = false }) { Text("Pronto", color = Sys.Gold) } }
        )
    }
    if (addingVaccine) VaccineDialog(p, onDismiss = { addingVaccine = false })
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = Sys.PanelDark,
            title = { Text("Apagar ${p.name}?", color = Sys.Red) },
            text = { Text("A ficha, a foto, as vacinas e as quests de cuidado dele serão apagadas.", color = Sys.Text) },
            confirmButton = { TextButton(onClick = { Game.deletePet(p.id); confirmDelete = false }) { Text("Apagar", color = Sys.Red) } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancelar", color = Sys.Muted) } }
        )
    }
}

/** Criar ou editar a ficha do pet. */
@Composable
private fun PetDialog(p: Pet, onDismiss: () -> Unit, onCreated: (Pet) -> Unit) {
    var name by remember { mutableStateOf(p.name) }
    var species by remember { mutableStateOf(p.species) }
    var breed by remember { mutableStateOf(p.breed) }
    var sex by remember { mutableStateOf(p.sex) }
    var birth by remember { mutableStateOf(isoToDateDigits(p.birthDate)) }
    var weight by remember { mutableStateOf(if (p.weightKg > 0) "%.1f".format(p.weightKg).replace('.', ',') else "") }
    var neutered by remember { mutableStateOf(p.neutered) }
    var microchip by remember { mutableStateOf(p.microchip) }
    var insurance by remember { mutableStateOf(p.insurance) }
    var insuranceNotes by remember { mutableStateOf(p.insuranceNotes) }
    var vet by remember { mutableStateOf(p.vet) }
    var vetPhone by remember { mutableStateOf(p.vetPhone) }
    var notes by remember { mutableStateOf(p.notes) }
    var photo by remember { mutableStateOf(if (p.id == 0L) null else loadBitmap(Game.petPhotoFile(p.id))) }
    var original by remember { mutableStateOf(if (p.id == 0L) null else loadBitmap(Game.petPhotoOriginalFile(p.id))) }
    var photoChanged by remember { mutableStateOf(false) }
    val birthDate = dateDigitsToDate(birth)?.takeIf { !it.isAfter(LocalDate.now()) && it.year >= 1980 }
    val birthOk = birth.isEmpty() || birthDate != null
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Sys.PanelDark,
        title = { Text(if (p.id == 0L) "Novo companheiro" else "Ficha de ${p.name}", color = Sys.Gold) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                PhotoEditor(photo, original, species.icon, Sys.Gold, onChange = { bmp, orig -> photo = bmp; original = orig; photoChanged = true })
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(name, { name = it.take(30) }, label = { Text("Nome") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Text("Espécie", color = Sys.Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
                FlowChips { PetSpecies.entries.forEach { s -> Chip(s.label, species == s, color = Sys.Gold) { species = s } } }
                OutlinedTextField(breed, { breed = it.take(40) }, label = { Text("Raça (opcional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                FlowChips { listOf("Macho", "Fêmea").forEach { s -> Chip(s, sex == s) { sex = if (sex == s) "" else s } } }
                OutlinedTextField(
                    birth, { birth = it.filter(Char::isDigit).take(8) }, label = { Text("Nascimento (aprox.) dd/mm/aaaa") }, singleLine = true,
                    visualTransformation = DateMask(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    isError = !birthOk && birth.length == 8, modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    weight, { weight = it.filter { c -> c.isDigit() || c == ',' || c == '.' }.take(5) }, label = { Text("Peso (kg)") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
                    Text("Castrado(a)", color = Sys.Text, modifier = Modifier.weight(1f))
                    SysSwitch(checked = neutered, onCheckedChange = { neutered = it })
                }
                SystemDivider("SAÚDE", Sys.Gold)
                OutlinedTextField(insurance, { insurance = it.take(40) }, label = { Text("Plano de saúde (nome)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(insuranceNotes, { insuranceNotes = it.take(200) }, label = { Text("Carteirinha, carências, telefone do plano") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(vet, { vet = it.take(40) }, label = { Text("Veterinário / clínica") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    vetPhone, { vetPhone = it.take(20) }, label = { Text("Telefone do veterinário") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(microchip, { microchip = it.take(20) }, label = { Text("Microchip (opcional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(notes, { notes = it.take(300) }, label = { Text("Ração, alergias, remédios, manias...") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank() && birthOk, onClick = {
                val pet = p.copy(
                    name = name, species = species, breed = breed.trim(), sex = sex, birthDate = birthDate?.toString() ?: "",
                    weightKg = weight.replace(',', '.').toDoubleOrNull() ?: 0.0, neutered = neutered, microchip = microchip.trim(),
                    insurance = insurance.trim(), insuranceNotes = insuranceNotes.trim(), vet = vet.trim(), vetPhone = vetPhone.trim(), notes = notes.trim()
                )
                Game.savePet(pet)
                val saved = if (p.id == 0L) Game.data.pets.lastOrNull() else Game.data.pets.find { it.id == p.id }
                if (saved != null && photoChanged) storePetPhoto(saved.id, photo, original)
                if (p.id == 0L) saved?.let(onCreated)
                onDismiss()
            }) { Text("Salvar", color = Sys.Gold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar", color = Sys.Muted) } }
    )
}

/** Escolher os cuidados que viram quests (diárias, semanais, mensais e anuais). */
@Composable
fun PetCareDialog(p: Pet, onDismiss: () -> Unit) {
    val existing = Game.data.quests.filter { it.petId == p.id }.map { it.title.substringBefore(" (") }.toSet()
    val options = petCareFor(p.species).filter { it.title !in existing }
    var chosen by remember { mutableStateOf(options.filter { it.daily }.toSet()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Sys.PanelDark,
        title = { Text("Cuidados de ${p.name}", color = Sys.Gold) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (options.isEmpty()) SectionHint("Todos os cuidados sugeridos já viraram quests.")
                else SectionHint("Marque o que você faz por ${p.name}. Cada um vira uma quest ligada a ele: fazer dá XP e aumenta o vínculo.")
                options.forEach { t -> CareRow(t, t in chosen) { chosen = if (t in chosen) chosen - t else chosen + t } }
            }
        },
        confirmButton = {
            TextButton(enabled = chosen.isNotEmpty(), onClick = { Game.addPetCare(p, options.filter { it in chosen }); onDismiss() }) {
                Text("Criar ${chosen.size} quest(s)", color = Sys.Gold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Agora não", color = Sys.Muted) } }
    )
}

@Composable
private fun CareRow(t: PetCareTemplate, checked: Boolean, onToggle: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable { onToggle() }) {
        Checkbox(checked, { onToggle() }, colors = CheckboxDefaults.colors(checkedColor = Sys.Gold, uncheckedColor = Sys.BlueDim))
        Column(Modifier.weight(1f)) {
            Text(t.title, color = Sys.Text, fontSize = 14.sp)
            Text(if (t.daily) "todo dia" else Game.recurLabel(t.recur), color = Sys.Muted, fontSize = 11.sp)
        }
    }
}

@Composable
private fun VaccineDialog(p: Pet, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(isoToDateDigits(LocalDate.now().toString())) }
    var next by remember { mutableStateOf("") }
    val dateOk = dateDigitsToDate(date)
    val nextOk = next.isEmpty() || dateDigitsToDate(next) != null
    val suggestions = when (p.species) {
        PetSpecies.GATO -> listOf("V4", "V5", "Antirrábica", "FeLV", "Vermífugo", "Antipulgas")
        PetSpecies.CACHORRO -> listOf("V8", "V10", "Antirrábica", "Gripe canina", "Giárdia", "Vermífugo", "Antipulgas")
        else -> listOf("Vermífugo", "Consulta")
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Sys.PanelDark,
        title = { Text("Vacina ou remédio de ${p.name}", color = Sys.Green) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                FlowChips { suggestions.forEach { s -> Chip(s, name == s, color = Sys.Green) { name = s } } }
                OutlinedTextField(name, { name = it.take(40) }, label = { Text("Nome") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    date, { date = it.filter(Char::isDigit).take(8) }, label = { Text("Tomou em (dd/mm/aaaa)") }, singleLine = true,
                    visualTransformation = DateMask(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    next, { next = it.filter(Char::isDigit).take(8) }, label = { Text("Próxima dose (opcional)") }, singleLine = true,
                    visualTransformation = DateMask(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth()
                )
                FlowChips {
                    listOf("+1 mês" to 1L, "+3 meses" to 3L, "+1 ano" to 12L).forEach { (l, m) ->
                        Chip(l, false, color = Sys.Green) { next = isoToDateDigits((dateOk ?: LocalDate.now()).plusMonths(m).toString()) }
                    }
                }
                SectionHint("Com a próxima dose, o app avisa 30 dias antes. Confirme as datas com o veterinário.")
            }
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank() && dateOk != null && nextOk, onClick = {
                Game.addVaccine(p.id, name, dateOk.toString(), dateDigitsToDate(next)?.toString())
                onDismiss()
            }) { Text("Salvar", color = Sys.Green) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar", color = Sys.Muted) } }
    )
}

private fun fmtDateBr(iso: String): String =
    runCatching { LocalDate.parse(iso).let { "%02d/%02d/%04d".format(it.dayOfMonth, it.monthValue, it.year) } }.getOrDefault(iso)

/** Grava (ou apaga, se [photo] for null) a foto do pet e a original sem estilo. */
private fun storePetPhoto(id: Long, photo: Bitmap?, original: Bitmap?) {
    if (photo == null) {
        runCatching { Game.petPhotoFile(id).delete(); Game.petPhotoOriginalFile(id).delete() }
    } else {
        if (!saveJpeg(photo, Game.petPhotoFile(id))) { Game.notify("Não consegui salvar a foto."); return }
        if (original != null) saveJpeg(original, Game.petPhotoOriginalFile(id), 90)
    }
    Game.petPhotoChanged(id)
}
