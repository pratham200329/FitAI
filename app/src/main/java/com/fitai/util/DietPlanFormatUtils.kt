package com.fitai.util

import com.fitai.domain.model.DietPlan

data class ParsedMeal(
    val slot: String,
    val items: String
)

data class ParsedDayPlan(
    val title: String,
    val meals: List<ParsedMeal>
)

object DietPlanFormatUtils {
    private val dayHeaderRegex = Regex("""^(?:#+\s*)?(?:\*\*)?\s*day\s*\d+.*$""", RegexOption.IGNORE_CASE)
    private val mealSlotRegex = Regex(
        """^(breakfast|mid[- ]?morning|morning snack|lunch|evening snack|dinner|pre[- ]?workout|post[- ]?workout|bedtime)\s*[:\-]\s*(.+)$""",
        RegexOption.IGNORE_CASE
    )
    private val timedMealRegex = Regex(
        """^(\d{1,2}(?::\d{2})?\s?(?:am|pm))\s*[:\-]\s*(.+)$""",
        RegexOption.IGNORE_CASE
    )
    private val strictSlots = listOf("Breakfast", "Lunch", "Dinner", "Snacks")

    fun toStrictTemplate(content: String, targetDays: Int = 7): String {
        val parsed = parse(content)
        if (parsed.isEmpty()) return ""

        val builder = StringBuilder()
        val daysToRender = maxOf(targetDays, parsed.size)

        for (dayIndex in 0 until daysToRender) {
            val day = parsed.getOrNull(dayIndex)
            val bySlot = day?.meals
                ?.groupBy { canonicalSlot(it.slot) }
                ?.mapValues { entry ->
                    entry.value.joinToString("; ") { it.items.replace("\n", " ").trim() }
                }
                .orEmpty()

            builder.appendLine("Day ${dayIndex + 1}")
            strictSlots.forEach { slot ->
                val value = bySlot[slot]
                    ?.takeIf { it.isNotBlank() }
                    ?: fallbackMeal(slot, dayIndex)
                builder.appendLine("$slot: $value")
            }
            builder.appendLine()
        }

        return builder.toString().trim()
    }

    fun parse(content: String): List<ParsedDayPlan> {
        val lines = content.lines().map { normalizeLine(it) }.filter { it.isNotBlank() }
        if (lines.isEmpty()) return emptyList()

        val days = mutableListOf<ParsedDayPlan>()
        var currentDayTitle = "Diet Plan"
        var currentMeals = mutableListOf<ParsedMeal>()

        fun flushDay() {
            if (currentMeals.isNotEmpty()) {
                days += ParsedDayPlan(title = currentDayTitle, meals = currentMeals.toList())
                currentMeals = mutableListOf()
            }
        }

        for (line in lines) {
            if (dayHeaderRegex.matches(line)) {
                flushDay()
                currentDayTitle = cleanHeading(line)
                continue
            }

            val mealMatch = mealSlotRegex.find(line)
            if (mealMatch != null) {
                currentMeals += ParsedMeal(
                    slot = titleCase(mealMatch.groupValues[1]),
                    items = mealMatch.groupValues[2].trim()
                )
                continue
            }

            val timedMatch = timedMealRegex.find(line)
            if (timedMatch != null) {
                currentMeals += ParsedMeal(
                    slot = timedMatch.groupValues[1].uppercase(),
                    items = timedMatch.groupValues[2].trim()
                )
                continue
            }

            if (currentMeals.isEmpty()) {
                currentMeals += ParsedMeal(slot = "Plan", items = line)
            } else {
                val last = currentMeals.removeAt(currentMeals.lastIndex)
                currentMeals += last.copy(items = "${last.items}\n$line")
            }
        }

        flushDay()
        if (days.isEmpty()) {
            return listOf(
                ParsedDayPlan(
                    title = "Diet Plan",
                    meals = lines.map { ParsedMeal(slot = "Plan", items = it) }
                )
            )
        }
        return days
    }

    fun toPrintableText(plan: DietPlan): String {
        val sections = parse(plan.content)
        val builder = StringBuilder()
        builder.appendLine(plan.title)
        builder.appendLine("Duration: ${plan.duration}")
        if (plan.calories > 0) builder.appendLine("Target calories: ${plan.calories} kcal")
        builder.appendLine()

        sections.forEach { day ->
            builder.appendLine(day.title)
            day.meals.forEach { meal ->
                builder.appendLine("- ${meal.slot}: ${meal.items.replace("\n", " ")}")
            }
            builder.appendLine()
        }
        return builder.toString().trim()
    }

    private fun normalizeLine(raw: String): String {
        return raw.trim()
            .removePrefix("- ")
            .removePrefix("* ")
            .replace("**", "")
            .trim()
    }

    private fun cleanHeading(line: String): String {
        return line.replace("#", "").replace("**", "").trim().replaceFirstChar {
            if (it.isLowerCase()) it.titlecase() else it.toString()
        }
    }

    private fun titleCase(value: String): String {
        return value.lowercase().split(" ", "-").joinToString(" ") { token ->
            token.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
        }
    }

    private fun canonicalSlot(raw: String): String {
        val value = raw.lowercase().trim()
        return when {
            "breakfast" in value || "morning" in value -> "Breakfast"
            "lunch" in value || "afternoon" in value -> "Lunch"
            "dinner" in value || "night" in value || "bed" in value -> "Dinner"
            "snack" in value || "pre" in value || "post" in value -> "Snacks"
            else -> "Snacks"
        }
    }

    private fun fallbackMeal(slot: String, dayIndex: Int): String {
        return when (slot) {
            "Breakfast" -> "Oats + fruits + nuts"
            "Lunch" -> "Roti/rice + dal + mixed vegetables"
            "Dinner" -> "Lean protein + vegetables + salad"
            else -> "Fruit or nuts and hydration"
        } + " (Day ${dayIndex + 1} placeholder)"
    }
}

