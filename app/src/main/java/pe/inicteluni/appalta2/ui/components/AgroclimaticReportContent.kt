package pe.inicteluni.appalta2.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.google.gson.JsonElement
import com.google.gson.JsonPrimitive
import pe.inicteluni.appalta2.data.models.AgroclimaticReport
import pe.inicteluni.appalta2.ui.components.agroclimatic.AgroclimaticAssessmentSection
import pe.inicteluni.appalta2.ui.components.agroclimatic.ClimateConditionsSection

@Composable
fun AgroclimaticReportContent(
    report: AgroclimaticReport,
    modifier: Modifier = Modifier
) {
    val analysis = report.analysis

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {

        // 1. Condiciones climáticas recientes
        ReportSectionTitle(
            number = 1,
            title = "Condiciones climáticas recientes"
        )

        ClimateConditionsSection(
            conditions = analysis.climateConditions
        )

        // 2. Evidencia científica y desarrollo de la plaga
        ReportSectionTitle(
            number = 2,
            title = "Evidencia científica y desarrollo de la plaga"
        )

        ReportParagraph(
            text = analysis.scientificEvidence,
            emptyMessage = "No hay evidencia científica disponible."
        )

        // 3. Contexto estacional y geográfico
        ReportSectionTitle(
            number = 3,
            title = "Contexto estacional y geográfico"
        )

        ReportParagraph(
            text = analysis.seasonalGeographicContext,
            emptyMessage = "No hay información de contexto disponible."
        )

        // 4. Evaluación agroclimática
        ReportSectionTitle(
            number = 4,
            title = "Evaluación agroclimática"
        )

        AgroclimaticAssessmentSection(
            conclusion = analysis.overallConclusion
        )

    }
}

@Composable
private fun ReportSectionTitle(
    number: Int,
    title: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(9.dp),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
    ) {
        Surface(
            shape = RoundedCornerShape(7.dp),
            color = Color(0xFFDDF7E9)
        ) {
            Text(
                text = number.toString(),
                modifier = Modifier.padding(
                    horizontal = 9.dp,
                    vertical = 5.dp
                ),
                color = Color(0xFF16834B),
                style = MaterialTheme.typography.labelLarge
            )
        }

        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun ReportParagraph(
    text: String?,
    emptyMessage: String
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = androidx.compose.foundation.BorderStroke(
            0.8.dp,
            MaterialTheme.colorScheme.outlineVariant
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = 0.dp
        )
    ) {
        Text(
            text = text?.takeIf { it.isNotBlank() } ?: emptyMessage,
            modifier = Modifier.padding(16.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun ReportJsonFieldList(
    items: List<JsonElement>,
    fieldName: String,
    emptyMessage: String
) {
    val values = items.mapNotNull { item ->

        if (!item.isJsonObject) {
            null
        } else {
            item.asJsonObject
                .get(fieldName)
                ?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isString }
                ?.asString
                ?.takeIf { it.isNotBlank() }
        }
    }

    if (values.isEmpty()) {
        Text(
            text = emptyMessage,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        return
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        values.forEach { value ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                Text(
                    text = "•",
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.titleMedium
                )

                Text(
                    text = value,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}

@Composable
private fun ReportJsonItem(
    element: JsonElement
) {
    when {
        element.isJsonNull -> Unit

        element.isJsonPrimitive -> {
            val primitive = element.asJsonPrimitive

            Text(
                text = primitive.asDisplayText(),
                style = MaterialTheme.typography.bodyMedium
            )
        }

        element.isJsonArray -> {
            element.asJsonArray.forEach { child ->
                ReportJsonItem(child)
            }
        }

        element.isJsonObject -> {
            element.asJsonObject.entrySet().forEach { entry ->

                Column(
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = entry.key
                            .replace("_", " ")
                            .replaceFirstChar { it.uppercase() },
                        style = MaterialTheme.typography.labelLarge
                    )

                    ReportJsonItem(entry.value)
                }
            }
        }
    }
}

private fun JsonPrimitive.asDisplayText(): String {
    return when {
        isString -> asString
        isBoolean -> asBoolean.toString()
        isNumber -> asNumber.toString()
        else -> toString()
    }
}
