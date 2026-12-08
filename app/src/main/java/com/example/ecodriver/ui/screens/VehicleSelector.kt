package com.example.ecodriver.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ecodriver.data.EcoDb
import com.example.ecodriver.data.EpaVehicles
import com.example.ecodriver.data.Vehicle
import com.example.ecodriver.data.activeVehicleId
import com.example.ecodriver.data.ensureActiveVehicle
import com.example.ecodriver.data.setActiveVehicle
import com.example.ecodriver.data.usdText
import com.example.ecodriver.ui.components.CardShape
import com.example.ecodriver.ui.components.ConfirmDialog
import com.example.ecodriver.ui.components.EcoTitle
import com.example.ecodriver.ui.components.GreenButton
import com.example.ecodriver.ui.components.ScreenPadding
import com.example.ecodriver.ui.components.ecoFieldColors
import com.example.ecodriver.ui.theme.Amber
import com.example.ecodriver.ui.theme.Background
import com.example.ecodriver.ui.theme.ButtonGreen
import com.example.ecodriver.ui.theme.CardBg
import com.example.ecodriver.ui.theme.TextPrimary
import com.example.ecodriver.ui.theme.TextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.Locale

@Composable
fun VehicleSelectorScreen() {
    val dao = EcoDb.db.vehicles()
    val vehicles by remember { dao.all() }.collectAsState(emptyList())
    val scope = rememberCoroutineScope()
    VehicleSelectorContent(
        vehicles = vehicles,
        activeId = activeVehicleId,
        onSelect = ::setActiveVehicle,
        onSave = { v -> scope.launch { if (v.id == 0L) dao.insert(v) else dao.update(v) } },
        onDelete = { v -> scope.launch { dao.delete(v); ensureActiveVehicle() } },
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun VehicleSelectorContent(
    vehicles: List<Vehicle>,
    activeId: Long,
    onSelect: (Long) -> Unit,
    onSave: (Vehicle) -> Unit,
    onDelete: (Vehicle) -> Unit,
) {
    var editing by remember { mutableStateOf<Vehicle?>(null) }
    var adding by remember { mutableStateOf(false) }

    LazyColumn(
        Modifier.fillMaxSize().background(Background),
        contentPadding = ScreenPadding,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { EcoTitle("Vehicles") }
        item { Text("Tap to select. Long-press to edit.", color = TextSecondary, fontSize = 14.sp) }
        items(vehicles, key = { it.id }) { v ->
            val active = v.id == activeId
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(CardBg, CardShape)
                    .border(2.dp, if (active) ButtonGreen else Color.Transparent, CardShape)
                    .combinedClickable(onClick = { onSelect(v.id) }, onLongClick = { editing = v })
                    .padding(16.dp)
            ) {
                Text(v.displayName, color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    String.format(Locale.US, "Baseline %.1f MPG · %s/gal", v.baselineMpg, usdText(v.fuelPricePerGal)),
                    color = TextSecondary, fontSize = 14.sp,
                )
                if (v.engineL == null) Text("Add engine size (long-press to edit)", color = Amber, fontSize = 14.sp)
                if (active) Text("Active", color = ButtonGreen, fontSize = 14.sp)
            }
        }
        item { GreenButton("Add vehicle", Modifier.fillMaxWidth()) { adding = true } }
    }

    if (adding || editing != null) {
        VehicleDialog(
            initial = editing,
            onDismiss = { adding = false; editing = null },
            onSave = onSave,
            onDelete = onDelete,
        )
    }
}

@Composable
private fun VehicleDialog(
    initial: Vehicle?,
    onDismiss: () -> Unit,
    onSave: (Vehicle) -> Unit,
    onDelete: (Vehicle) -> Unit,
) {
    fun Double.str() = if (this == 0.0) "" else toString()
    var make by remember { mutableStateOf(initial?.make ?: "") }
    var model by remember { mutableStateOf(initial?.model ?: "") }
    var year by remember { mutableStateOf(initial?.year?.takeIf { it > 0 }?.toString() ?: "") }
    var tank by remember { mutableStateOf(initial?.tankGal?.str() ?: "") }
    var mpg by remember { mutableStateOf(initial?.baselineMpg?.str() ?: "") }
    var price by remember { mutableStateOf(initial?.fuelPricePerGal?.str() ?: "") }
    var engine by remember { mutableStateOf(initial?.engineL?.toString() ?: "") }
    var epaEngineL by remember { mutableStateOf<Double?>(null) } // from the picked EPA variant, only to cross-check
    var confirmDelete by remember { mutableStateOf(false) }

    val maxYear = Calendar.getInstance().get(Calendar.YEAR) + 1
    val yearOk = year.toIntOrNull()?.let { it in MIN_OBD2_YEAR..maxYear } == true
    fun positive(s: String) = (s.toDoubleOrNull() ?: 0.0) > 0
    val engineL = engine.toDoubleOrNull()?.takeIf { it in ENGINE_L_RANGE }

    // EPA list drives the Make/Model suggestions and the Variant picker; manual entry still works without it.
    val context = LocalContext.current
    val epa by produceState<EpaVehicles?>(null) { value = withContext(Dispatchers.IO) { EpaVehicles.get(context) } }
    val y = year.toIntOrNull()?.takeIf { yearOk }
    val makes = if (epa != null && y != null) epa!!.makes(y) else emptyList()
    val models = if (epa != null && y != null) epa!!.models(y, make.trim()) else emptyList()
    val variants = if (epa != null && y != null) epa!!.variants(y, make.trim(), model.trim()) else emptyList()

    val valid = make.isNotBlank() && yearOk && positive(tank) && positive(mpg) && positive(price) && engineL != null

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardBg,
        titleContentColor = TextPrimary,
        title = { Text(if (initial == null) "Add vehicle" else "Edit vehicle") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Field("Year ($MIN_OBD2_YEAR–$maxYear)", year, { year = it }, KeyboardType.Number, !yearOk)
                SuggestField("Make", make, { make = it }, makes, isError = make.isBlank())
                SuggestField("Model", model, { model = it }, models)
                if (variants.isNotEmpty()) {
                    VariantPicker(variants.map { it.label }) { i ->
                        val v = variants[i]
                        make = v.make; model = v.model; mpg = v.combMpg.toDouble().toString()
                        epaEngineL = v.displ.toDoubleOrNull() // not filled in: the user types the size themselves
                    }
                }
                Field("Baseline MPG (EPA combined)", mpg, { mpg = it }, KeyboardType.Decimal, !positive(mpg))
                Field("Engine size (L)", engine, { engine = it }, KeyboardType.Decimal, engineL == null)
                when {
                    engine.isNotEmpty() && engineL == null ->
                        Text("Enter liters, e.g. 1.8 (between 0.6 and 8.5)", color = Amber, fontSize = 13.sp)
                    engineL != null && epaEngineL != null && kotlin.math.abs(engineL - epaEngineL!!) > 0.05 ->
                        Text("EPA lists $epaEngineL L for the engine you picked. Check your car's engine size.", color = Amber, fontSize = 13.sp)
                    engine.isEmpty() ->
                        Text("Needed to estimate MPG on cars without a MAF sensor. It's on the window sticker or in the owner's manual.", color = TextSecondary, fontSize = 13.sp)
                }
                Field("Tank size (gal)", tank, { tank = it }, KeyboardType.Decimal, !positive(tank))
                Field("Fuel price ($/gal)", price, { price = it }, KeyboardType.Decimal, !positive(price))
                if (initial != null) {
                    TextButton(onClick = { confirmDelete = true }) { Text("Delete vehicle", color = Amber) }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = valid, onClick = {
                onSave(
                    Vehicle(
                        id = initial?.id ?: 0,
                        make = make.trim(),
                        model = model.trim(),
                        year = year.toInt(),
                        tankGal = tank.toDouble(),
                        baselineMpg = mpg.toDouble(),
                        fuelPricePerGal = price.toDouble(),
                        engineL = engineL,
                    )
                )
                onDismiss()
            }) { Text("Save", color = if (valid) ButtonGreen else TextSecondary) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = TextPrimary) } },
    )

    if (confirmDelete && initial != null) {
        ConfirmDialog(
            title = "Delete ${initial.displayName}?",
            body = "All trips logged for this vehicle are deleted too. This can't be undone.",
            confirmText = "Delete",
            onConfirm = { onDelete(initial); onDismiss() },
            onDismiss = { confirmDelete = false },
        )
    }
}

// EPA's smallest and largest gasoline engines (Smart fortwo 0.6 L to 8.4 L V10)
private val ENGINE_L_RANGE = 0.6..8.5
private const val MIN_OBD2_YEAR = 1996 // OBD-II became mandatory in the US for model year 1996

@Composable
private fun Field(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    keyboard: KeyboardType = KeyboardType.Text,
    isError: Boolean = false,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        isError = isError && value.isNotEmpty(),
        keyboardOptions = KeyboardOptions(keyboardType = keyboard),
        colors = ecoFieldColors(),
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
    )
}

/** Text field that suggests matching options as you type; any text is still allowed. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SuggestField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    options: List<String>,
    isError: Boolean = false,
) {
    var expanded by remember { mutableStateOf(false) }
    val shown = options.filter { it.contains(value.trim(), ignoreCase = true) && !it.equals(value.trim(), true) }
    ExposedDropdownMenuBox(expanded = expanded && shown.isNotEmpty(), onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            value = value,
            onValueChange = { onChange(it); expanded = true },
            label = { Text(label) },
            singleLine = true,
            isError = isError && value.isNotEmpty(),
            colors = ecoFieldColors(),
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryEditable),
        )
        ExposedDropdownMenu(expanded = expanded && shown.isNotEmpty(), onDismissRequest = { expanded = false }) {
            shown.forEach { opt ->
                DropdownMenuItem(text = { Text(opt) }, onClick = { onChange(opt); expanded = false })
            }
        }
    }
}

/** Read-only picker for EPA engine/transmission variants; choosing one fills Baseline MPG. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VariantPicker(labels: List<String>, onPick: (Int) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    var picked by remember(labels) { mutableStateOf("") }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            value = picked,
            onValueChange = {},
            readOnly = true,
            label = { Text("Engine / transmission (${labels.size} EPA matches)") },
            placeholder = { Text("Pick to fill MPG") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            colors = ecoFieldColors(),
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            labels.forEachIndexed { i, l ->
                DropdownMenuItem(text = { Text(l) }, onClick = { picked = l; onPick(i); expanded = false })
            }
        }
    }
}

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun VehicleSelectorPreview() {
    VehicleSelectorContent(
        vehicles = listOf(
            Vehicle(1, "Honda", "Civic", 2014, 13.2, 33.0, 3.49),
            Vehicle(2, "Toyota", "Tacoma", 2019, 21.0, 20.0, 3.49, 3.5),
        ),
        activeId = 1,
        onSelect = {}, onSave = {}, onDelete = {},
    )
}
