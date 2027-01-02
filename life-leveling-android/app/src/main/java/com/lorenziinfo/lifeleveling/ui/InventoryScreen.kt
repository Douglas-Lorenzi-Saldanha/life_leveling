package com.lorenziinfo.lifeleveling.ui

import com.lorenziinfo.lifeleveling.data.addToShopping
import com.lorenziinfo.lifeleveling.data.buyShopping
import com.lorenziinfo.lifeleveling.data.deleteShopping
import com.lorenziinfo.lifeleveling.data.saveShopping
import com.lorenziinfo.lifeleveling.data.ShoppingItem
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lorenziinfo.lifeleveling.data.Game
import com.lorenziinfo.lifeleveling.data.Item
import com.lorenziinfo.lifeleveling.data.ItemCategory
import com.lorenziinfo.lifeleveling.data.consumeItem
import com.lorenziinfo.lifeleveling.data.daysToExpiry
import com.lorenziinfo.lifeleveling.data.deleteItem
import com.lorenziinfo.lifeleveling.data.discardItem
import com.lorenziinfo.lifeleveling.data.expiringItems
import com.lorenziinfo.lifeleveling.data.isExpired
import com.lorenziinfo.lifeleveling.data.money
import com.lorenziinfo.lifeleveling.data.showMoney
import com.lorenziinfo.lifeleveling.data.parseMoney
import com.lorenziinfo.lifeleveling.data.saveItem

/** Raridade pelo valor estimado, como num RPG. */
enum class Rarity(val label: String, val color: Color) {
    COMUM("Comum", Color(0xFF9AA4B2)),
    INCOMUM("Incomum", Color(0xFF4ADE80)),
    RARO("Raro", Color(0xFF3DA9FC)),
    EPICO("Épico", Color(0xFFB57BFF)),
    LENDARIO("Lendário", Color(0xFFFFC94D));

    companion object {
        fun of(item: Item): Rarity = when {
            item.value >= 3000 -> LENDARIO
            item.value >= 1000 -> EPICO
            item.value >= 300 -> RARO
            item.value >= 100 -> INCOMUM
            else -> COMUM
        }
    }
}

@Composable
fun InventoryScreen() {
    val d = Game.data
    var search by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf<ItemCategory?>(null) }
    var editing by remember { mutableStateOf<Item?>(null) }
    var shownItems by remember { mutableStateOf(40) }

    val shown = d.items
        .filter { filter == null || it.category == filter }
        .filter {
            search.isBlank() || it.name.contains(search, ignoreCase = true) ||
                it.location.contains(search, ignoreCase = true) || it.notes.contains(search, ignoreCase = true)
        }
        .sortedWith(
            compareBy<Item> { Game.daysToExpiry(it)?.takeIf { d -> d <= 3 } ?: Long.MAX_VALUE }
                .thenByDescending { Rarity.of(it).ordinal }
                .thenBy { it.name.lowercase() }
        )
    var discarding by remember { mutableStateOf<Item?>(null) }
    var shopEdit by remember { mutableStateOf<ShoppingItem?>(null) }
    var buying by remember { mutableStateOf<ShoppingItem?>(null) }

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        QuickSetupButton(QuickSection.INVENTARIO)
        Spacer(Modifier.height(10.dp))
        SystemPanel(title = "INVENTÁRIO") {
            val totalQty = d.items.sumOf { it.quantity }
            val totalValue = d.items.sumOf { it.value * it.quantity }
            Row {
                Column(Modifier.weight(1f)) {
                    Text("$totalQty", color = Sys.Blue, fontSize = 28.sp, fontWeight = FontWeight.Black)
                    Text("itens", color = Sys.Muted, fontSize = 12.sp)
                }
                Column(Modifier.weight(1.4f)) {
                    Text(Game.showMoney(totalValue), color = Sys.Gold, fontSize = 20.sp, fontWeight = FontWeight.Black)
                    Text("valor estimado", color = Sys.Muted, fontSize = 12.sp)
                }
            }
            Spacer(Modifier.height(8.dp))
            Row {
                Rarity.entries.reversed().forEach { r ->
                    val n = d.items.count { Rarity.of(it) == r }
                    Text("● $n", color = r.color, fontSize = 12.sp, modifier = Modifier.padding(end = 10.dp))
                }
            }
            SectionHint("Raridade pelo valor: Comum < R$ 100 · Incomum · Raro ≥ 300 · Épico ≥ 1.000 · Lendário ≥ 3.000")
        }

        // ------------------------------------------- lista de compras
        SystemPanel(title = "LISTA DE COMPRAS", accent = Sys.Gold) {
            if (d.shopping.isEmpty()) SectionHint("Anote o que precisa comprar. Quando comprar, toque em ✓ e o item vai para o inventário. Alimento que acaba entra aqui sozinho.")
            d.shopping.forEach { s ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 3.dp)) {
                    Column(Modifier.weight(1f).clickableSfx { shopEdit = s }) {
                        Text("${s.quantity}× ${s.name}", color = Sys.Text)
                        Text(listOf(s.category.label, s.notes).filter { it.isNotBlank() }.joinToString(" · "), color = Sys.Muted, fontSize = 12.sp)
                    }
                    SysButton("✓ Comprei", color = Sys.Green) {
                        if (s.category == ItemCategory.ALIMENTOS) buying = s else Game.buyShopping(s.id)
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            SysButton("+ Adicionar à lista", Modifier.fillMaxWidth(), color = Sys.Gold) { shopEdit = ShoppingItem(0, "") }
        }

        // ------------------------------------------- alerta de validade
        val alert = Game.expiringItems(3)
        if (alert.isNotEmpty()) {
            val expired = alert.filter { Game.isExpired(it) }
            SystemPanel(title = if (expired.isNotEmpty()) "ALERTA: ALIMENTO VENCIDO" else "VALIDADE PRÓXIMA", accent = if (expired.isNotEmpty()) Sys.Red else Sys.Orange) {
                if (expired.isNotEmpty()) {
                    Text(
                        "Não consuma alimentos vencidos: podem causar intoxicação alimentar (vômito, diarreia, febre). Na dúvida, jogue fora.",
                        color = Sys.Red, fontWeight = FontWeight.Bold, fontSize = 13.sp
                    )
                    Spacer(Modifier.height(6.dp))
                }
                alert.forEach { item ->
                    val dd = Game.daysToExpiry(item) ?: 0
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(item.name, color = Sys.Text, fontWeight = FontWeight.Bold)
                            Text(expiryText(dd), color = expiryColor(dd), fontSize = 12.sp)
                        }
                        if (dd < 0) {
                            SysButton("Jogar fora", color = Sys.Red, filled = true) { discarding = item }
                        } else {
                            SysButton("Consumi 1", color = Sys.Green) { Game.consumeItem(item.id) }
                        }
                    }
                }
            }
        }

        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            label = { Text("Buscar item ou local") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        FlowChips {
            Chip("Todos", filter == null) { filter = null }
            ItemCategory.entries.forEach { c -> Chip(c.label, filter == c) { filter = if (filter == c) null else c } }
        }

        SysButton("+ Novo item", Modifier.fillMaxWidth(), filled = true) {
            editing = Item(id = 0, name = "", category = filter ?: ItemCategory.OUTROS)
        }

        if (shown.isEmpty()) {
            SectionHint(if (d.items.isEmpty()) "Inventário vazio. Comece pelos itens mais valiosos ou pelos que você vive procurando." else "Nada encontrado.")
        }
        shown.take(shownItems).forEach { item -> ItemSlot(item, onDiscard = { discarding = item }) { editing = item } }
        if (shown.size > shownItems) {
            SysButton("Mostrar mais (${shown.size - shownItems})", Modifier.fillMaxWidth(), color = Sys.Muted) { shownItems += 40 }
        }
        Spacer(Modifier.height(8.dp))
    }

    editing?.let { item -> ItemDialog(item, onDismiss = { editing = null }, onDiscard = { editing = null; discarding = item }) }
    discarding?.let { item -> DiscardDialog(item, onDismiss = { discarding = null }) }
    shopEdit?.let { s -> ShoppingDialog(s) { shopEdit = null } }
    buying?.let { s -> BuyDialog(s) { buying = null } }
}

private fun expiryText(days: Long): String = when {
    days < 0 -> "VENCIDO há ${-days} dia(s): não consuma"
    days == 0L -> "⚠ Vence HOJE"
    days == 1L -> "⚠ Vence amanhã"
    days <= 3 -> "⚠ Vence em $days dias"
    else -> "Validade: daqui a $days dias"
}

private fun expiryColor(days: Long) = when {
    days < 0 -> Sys.Red
    days <= 1 -> Sys.Red
    days <= 3 -> Sys.Orange
    else -> Sys.Muted
}

@Composable
private fun DiscardDialog(item: Item, onDismiss: () -> Unit) {
    val expired = Game.isExpired(item)
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Sys.PanelDark,
        title = { Text("Jogar fora ${item.name}?", color = if (expired) Sys.Red else Sys.Text) },
        text = {
            Text(
                if (expired) "Item vencido. Descartar é a escolha segura." else "O item sai do inventário e fica registrado no histórico.",
                color = Sys.Muted
            )
        },
        confirmButton = {
            TextButton(onClick = { Game.discardItem(item.id); onDismiss() }) { Text("Jogar fora", color = Sys.Red) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar", color = Sys.Muted) } }
    )
}

@Composable
private fun ItemSlot(item: Item, onDiscard: () -> Unit, onClick: () -> Unit) {
    val days = Game.daysToExpiry(item)
    val expired = days != null && days < 0
    val r = Rarity.of(item)
    val frame = when {
        expired -> Sys.Red
        days != null && days <= 3 -> Sys.Orange
        else -> r.color
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(if (expired) Sys.Red.copy(alpha = 0.15f) else Sys.Panel)
            .border(if (expired) 2.dp else 1.dp, frame.copy(alpha = if (expired) 1f else 0.6f), RoundedCornerShape(6.dp))
            .clickableSfx(onClick)
    ) {
        Box(
            Modifier
                .width(5.dp)
                .height(62.dp)
                .background(frame)
        )
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .padding(8.dp)
                .size(44.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(Sys.PanelDark)
                .border(1.dp, r.color.copy(alpha = 0.4f), RoundedCornerShape(4.dp))
        ) {
            SysIcon(if (expired) "caveira" else item.category.icon, color = if (expired) Sys.Red else r.color, size = 28.dp, frame = false,
                label = if (expired) "Vencido" else item.category.label)
        }
        Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
            Text(item.name, color = if (expired) Sys.Red else Sys.Text, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (days != null) {
                Text(expiryText(days), color = expiryColor(days), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            } else {
                Text(
                    listOf(r.label, item.location.takeIf { it.isNotBlank() }?.let { "📍 $it" } ?: "")
                        .filter { it.isNotBlank() }.joinToString(" · "),
                    color = r.color, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
        }
        Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(end = 12.dp)) {
            if (item.quantity > 1) Text("x${item.quantity}", color = Sys.Text, fontWeight = FontWeight.Bold)
            if (expired) {
                SysIcon(
                    "lixeira", color = Sys.Red, size = 26.dp, frame = false, label = "Jogar fora",
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .border(1.dp, Sys.Red, RoundedCornerShape(4.dp))
                        .clickableSfx(onDiscard)
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                )
            } else if (item.value > 0) {
                Text(Game.showMoney(item.value), color = Sys.Muted, fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun ShoppingDialog(s: ShoppingItem, onDismiss: () -> Unit) {
    val isNew = s.id == 0L
    var name by remember { mutableStateOf(s.name) }
    var category by remember { mutableStateOf(s.category) }
    var quantity by remember { mutableStateOf(s.quantity) }
    var notes by remember { mutableStateOf(s.notes) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Sys.PanelDark,
        title = { Text(if (isNew) "Adicionar à lista" else "Editar item da lista", color = Sys.Gold) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(name, { name = it }, label = { Text("O que comprar?") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                Text("Categoria (no inventário)", color = Sys.Muted, fontSize = 12.sp)
                FlowChips { ItemCategory.entries.forEach { c -> Chip(c.label, category == c) { category = c } } }
                Stepper("Quantidade", quantity, "", min = 1, max = 999) { quantity = it }
                OutlinedTextField(notes, { notes = it }, label = { Text("Observação (marca, tamanho...)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank(), onClick = {
                Game.saveShopping(s.copy(name = name, category = category, quantity = quantity, notes = notes)); onDismiss()
            }) { Text(if (isNew) "Adicionar" else "Salvar", color = Sys.Gold) }
        },
        dismissButton = {
            Row {
                if (!isNew) TextButton(onClick = { Game.deleteShopping(s.id); onDismiss() }) { Text("Tirar da lista", color = Sys.Red) }
                TextButton(onClick = onDismiss) { Text("Cancelar", color = Sys.Muted) }
            }
        }
    )
}

/** Comprou um alimento: pergunta a validade (opcional) antes de ir para o inventário. */
@Composable
private fun BuyDialog(s: ShoppingItem, onDismiss: () -> Unit) {
    var expiry by remember { mutableStateOf("") }
    val expiryDate = dateDigitsToDate(expiry)
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Sys.PanelDark,
        title = { Text("Comprei: ${s.name}", color = Sys.Green) },
        text = {
            Column {
                OutlinedTextField(
                    expiry, { v -> expiry = v.filter { it.isDigit() }.take(8) },
                    label = { Text("Validade (opcional)") }, placeholder = { Text("dd/mm/aaaa") }, singleLine = true,
                    visualTransformation = DateMask(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    isError = expiry.length == 8 && expiryDate == null, modifier = Modifier.fillMaxWidth()
                )
                FlowChips {
                    listOf(3 to "+3 dias", 7 to "+1 semana", 30 to "+1 mês", 90 to "+3 meses").forEach { (days, label) ->
                        Chip(label, false) { expiry = isoToDateDigits(java.time.LocalDate.now().plusDays(days.toLong()).toString()) }
                    }
                }
                SectionHint("Vai para o inventário (${s.quantity}×). Se já tiver ${s.name}, soma na quantidade.")
            }
        },
        confirmButton = {
            TextButton(enabled = expiry.isEmpty() || expiryDate != null, onClick = { Game.buyShopping(s.id, expiryDate?.toString()); onDismiss() }) { Text("Pôr no inventário", color = Sys.Green) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar", color = Sys.Muted) } }
    )
}

@Composable
private fun ItemDialog(item: Item, onDismiss: () -> Unit, onDiscard: () -> Unit) {
    val isNew = item.id == 0L
    var name by remember { mutableStateOf(item.name) }
    var category by remember { mutableStateOf(item.category) }
    var quantity by remember { mutableStateOf(item.quantity) }
    var valueText by remember { mutableStateOf(if (item.value > 0) "%.2f".format(item.value) else "") }
    var location by remember { mutableStateOf(item.location) }
    var notes by remember { mutableStateOf(item.notes) }
    var confirmDelete by remember { mutableStateOf(false) }
    var expiry by remember { mutableStateOf(item.expiry?.let { isoToDateDigits(it) } ?: "") }
    val expiryDate = dateDigitsToDate(expiry)
    var kcalText by remember { mutableStateOf(if (item.kcal > 0) item.kcal.toString() else "") }
    var proteinText by remember { mutableStateOf(if (item.protein > 0) item.protein.toString() else "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Sys.PanelDark,
        title = { Text(if (isNew) "Novo item" else "Editar item", color = Sys.Blue) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(name, { name = it }, label = { Text("Nome") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                Text("Categoria", color = Sys.Muted, fontSize = 12.sp)
                FlowChips {
                    ItemCategory.entries.forEach { c -> Chip(c.label, category == c) { category = c } }
                }
                Stepper("Quantidade", quantity, "", min = 1, max = 999) { quantity = it }
                if (category == ItemCategory.ALIMENTOS || expiry.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        expiry, { v -> expiry = v.filter { it.isDigit() }.take(8) },
                        label = { Text("Validade") },
                        placeholder = { Text("dd/mm/aaaa") },
                        singleLine = true,
                        visualTransformation = DateMask(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        isError = expiry.length == 8 && expiryDate == null,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Atalhos:", color = Sys.Muted, fontSize = 12.sp)
                    FlowChips {
                        listOf(3 to "+3 dias", 7 to "+1 semana", 15 to "+15 dias", 30 to "+1 mês", 90 to "+3 meses").forEach { (days, label) ->
                            Chip(label, false) { expiry = isoToDateDigits(java.time.LocalDate.now().plusDays(days.toLong()).toString()) }
                        }
                        if (expiry.isNotEmpty()) Chip("Sem validade", false) { expiry = "" }
                    }
                    SectionHint("O Sistema avisa às 9h quando faltar 3 dias ou menos, e quando vencer.")
                }
                if (category == ItemCategory.ALIMENTOS) {
                    Row {
                        OutlinedTextField(
                            kcalText, { v -> kcalText = v.filter { it.isDigit() }.take(4) }, label = { Text("kcal (1 porção)") }, singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        OutlinedTextField(
                            proteinText, { v -> proteinText = v.filter { it.isDigit() }.take(3) }, label = { Text("Proteína (g)") }, singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f)
                        )
                    }
                    SectionHint("Opcional. Na Dieta, ao usar este item numa refeição, as calorias vêm sozinhas.")
                }
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    valueText,
                    { v -> valueText = v.filter { it.isDigit() || it == ',' || it == '.' } },
                    label = { Text("Valor estimado de 1 unidade (R$)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(location, { location = it }, label = { Text("Onde está guardado?") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(notes, { notes = it }, label = { Text("Observações") }, modifier = Modifier.fillMaxWidth())
                if (!isNew) {
                    Spacer(Modifier.height(10.dp))
                    if (item.category == ItemCategory.ALIMENTOS) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SysButton("Consumi 1", Modifier.weight(1f), color = Sys.Green) { Game.consumeItem(item.id); onDismiss() }
                            SysButton("Jogar fora", Modifier.weight(1f), color = Sys.Red, filled = true) { onDiscard() }
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                    SysButton("🛒 Pôr na lista de compras", Modifier.fillMaxWidth(), color = Sys.Gold) { Game.addToShopping(item) }
                    Spacer(Modifier.height(8.dp))
                    SysButton("Apagar item (sem registrar)", Modifier.fillMaxWidth(), color = Sys.Muted) { confirmDelete = true }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank() && (expiry.isEmpty() || expiryDate != null), onClick = {
                Game.saveItem(
                    item.copy(
                        name = name.trim(),
                        category = category,
                        quantity = quantity,
                        value = Game.parseMoney(valueText) ?: 0.0,
                        location = location.trim(),
                        notes = notes.trim(),
                        expiry = expiryDate?.toString(),
                        kcal = if (category == ItemCategory.ALIMENTOS) kcalText.toIntOrNull() ?: 0 else 0,
                        protein = if (category == ItemCategory.ALIMENTOS) proteinText.toIntOrNull() ?: 0 else 0
                    )
                )
                onDismiss()
            }) { Text(if (isNew) "Adicionar" else "Salvar", color = Sys.Blue) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar", color = Sys.Muted) } }
    )

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = Sys.PanelDark,
            title = { Text("Apagar ${item.name}?", color = Sys.Text) },
            confirmButton = {
                TextButton(onClick = { Game.deleteItem(item.id); confirmDelete = false; onDismiss() }) { Text("Apagar", color = Sys.Red) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancelar", color = Sys.Muted) } }
        )
    }
}
