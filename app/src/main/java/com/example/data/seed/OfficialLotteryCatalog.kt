package com.example.data.seed

import com.example.data.model.DayOfWeekUtil
import com.example.data.model.LotteryCategory
import com.example.data.model.LotteryEntity
import com.example.data.model.LotteryScheduleRuleEntity
import java.util.Calendar

data class ScheduleSpec(
    val days: List<Int>,
    val closeHour: Int,
    val closeMinute: Int,
    val precierreMinutes: Double
)

data class SeedLotterySpec(
    val id: Int,
    val name: String,
    val initials: String,
    val category: LotteryCategory,
    val operatingDaysLabel: String,
    val schedules: List<ScheduleSpec>
)

data class ExcludedInactiveLottery(
    val name: String,
    val initials: String,
    val originalCloseTime: String
)

/**
 * Official verified catalog parsed from Resumen_Ejecutivo_Cierres_lottery_2026-12-28.pdf.
 * Contains EXCLUSIVELY the 86 lotteries with Estado = ACTIVA.
 * The 5 INACTIVA lotteries (LOTEDOM, SP LOTEDOM-GM, SP PRIMERA PM-LOTEDOM,
 * SP PRIMERAMD-LOTEDOM, SP REAL-LOTEDOM) are explicitly excluded from scheduling.
 */
object OfficialLotteryCatalog {

    val EXCLUDED_INACTIVE_LOTTERIES: List<ExcludedInactiveLottery> = listOf(
        ExcludedInactiveLottery("LOTEDOM", "LTD", "5:55 PM"),
        ExcludedInactiveLottery("SP LOTEDOM-GM", "SP LOTEDOM-GM", "2:00 PM"),
        ExcludedInactiveLottery("SP PRIMERA PM-LOTEDOM", "SP PPM-LTD", "2:00 PM"),
        ExcludedInactiveLottery("SP PRIMERAMD-LOTEDOM", "SP PRIMERAMD-LOTEDOM", "12:00 PM"),
        ExcludedInactiveLottery("SP REAL-LOTEDOM", "SP REAL-LOTEDOM", "1:00 PM")
    )

    private fun everyDay(hour: Int, minute: Int, precierre: Double): List<ScheduleSpec> =
        listOf(ScheduleSpec(DayOfWeekUtil.ALL_DAYS, hour, minute, precierre))

    val ACTIVE_LOTTERIES: List<SeedLotterySpec> = listOf(
        // ==================== PAGE 1 (1..28) ====================
        SeedLotterySpec(1, "AG 10AM", "AG", LotteryCategory.PRINCIPAL, "Todos los días", everyDay(10, 0, 10.0)),
        SeedLotterySpec(2, "AG 10PM", "AG", LotteryCategory.PRINCIPAL, "Todos los días", everyDay(22, 0, 10.0)),
        SeedLotterySpec(3, "AG 11AM", "AG", LotteryCategory.PRINCIPAL, "Todos los días", everyDay(11, 0, 10.0)),
        SeedLotterySpec(4, "AG 12PM", "AG", LotteryCategory.PRINCIPAL, "Todos los días", everyDay(12, 0, 10.0)),
        SeedLotterySpec(5, "AG 1PM", "AG", LotteryCategory.PRINCIPAL, "Todos los días", everyDay(13, 0, 10.0)),
        SeedLotterySpec(6, "AG 2PM", "AG", LotteryCategory.PRINCIPAL, "Todos los días", everyDay(14, 0, 10.0)),
        SeedLotterySpec(7, "AG 3PM", "AG", LotteryCategory.PRINCIPAL, "Todos los días", everyDay(15, 0, 10.0)),
        SeedLotterySpec(8, "AG 4PM", "AG", LotteryCategory.PRINCIPAL, "Todos los días", everyDay(16, 0, 10.0)),
        SeedLotterySpec(9, "AG 5PM", "AG", LotteryCategory.PRINCIPAL, "Todos los días", everyDay(17, 0, 10.0)),
        SeedLotterySpec(10, "AG 6PM", "AG", LotteryCategory.PRINCIPAL, "Todos los días", everyDay(18, 0, 10.0)),
        SeedLotterySpec(11, "AG 7PM", "AG", LotteryCategory.PRINCIPAL, "Todos los días", everyDay(19, 0, 10.0)),
        SeedLotterySpec(12, "AG 8AM", "AG", LotteryCategory.PRINCIPAL, "Todos los días", everyDay(8, 0, 10.0)),
        SeedLotterySpec(13, "AG 8PM", "AG", LotteryCategory.PRINCIPAL, "Todos los días", everyDay(20, 0, 10.0)),
        SeedLotterySpec(14, "AG 9AM", "AG", LotteryCategory.PRINCIPAL, "Todos los días", everyDay(9, 0, 10.0)),
        SeedLotterySpec(15, "AG 9PM", "AG", LotteryCategory.PRINCIPAL, "Todos los días", everyDay(21, 0, 10.0)),
        SeedLotterySpec(16, "EL QUINIELON DIA", "EQMD", LotteryCategory.PRINCIPAL, "Todos los días", everyDay(12, 0, 5.0)),
        SeedLotterySpec(17, "EL QUINIELON FLASH", "EQF", LotteryCategory.PRINCIPAL, "Todos los días", everyDay(22, 1, 0.25)),
        SeedLotterySpec(18, "EL QUINIELON NOCHE", "EQPM", LotteryCategory.PRINCIPAL, "Todos los días", everyDay(19, 0, 5.0)),
        SeedLotterySpec(19, "FL MD", "FLMD", LotteryCategory.PRINCIPAL, "Todos los días", everyDay(13, 30, 10.0)),
        SeedLotterySpec(20, "FL PM", "FLPM", LotteryCategory.PRINCIPAL, "Todos los días", everyDay(21, 20, 0.0)),
        SeedLotterySpec(21, "GANAMAS", "GM", LotteryCategory.PRINCIPAL, "Todos los días", everyDay(14, 38, 2.0)),
        SeedLotterySpec(22, "HAITI BOLET 10:30 AM", "HT", LotteryCategory.PRINCIPAL, "Todos los días", everyDay(10, 30, 0.0)),
        SeedLotterySpec(23, "HAITI BOLET 5:30 PM", "HT", LotteryCategory.PRINCIPAL, "Todos los días", everyDay(17, 30, 0.0)),
        SeedLotterySpec(24, "HAITI BOLET 7:30 PM", "HT", LotteryCategory.PRINCIPAL, "Todos los días", everyDay(19, 30, 0.0)),
        SeedLotterySpec(25, "HAITI BOLET 8:30 AM", "HT", LotteryCategory.PRINCIPAL, "Todos los días", everyDay(8, 30, 0.0)),
        SeedLotterySpec(26, "HAITI BOLET LOTTERY 10:30 AM", "BL10:30 AM", LotteryCategory.PRINCIPAL, "Todos los días", everyDay(10, 30, 5.0)),
        SeedLotterySpec(27, "HAITI BOLET LOTTERY 11:30 AM", "BL11:30 AM", LotteryCategory.PRINCIPAL, "Todos los días", everyDay(11, 30, 5.0)),
        SeedLotterySpec(28, "HAITI BOLET LOTTERY 5:30 PM", "BL5:30 PM", LotteryCategory.PRINCIPAL, "Todos los días", everyDay(17, 30, 5.0)),

        // ==================== PAGE 2 (29..54) ====================
        SeedLotterySpec(29, "HAITI BOLET LOTTERY 6:30 PM", "BL6:30 PM", LotteryCategory.PRINCIPAL, "Todos los días", everyDay(18, 30, 5.0)),
        SeedLotterySpec(30, "HAITI BOLET LOTTERY 7:30 PM", "BL7:30 PM", LotteryCategory.PRINCIPAL, "Todos los días", everyDay(19, 30, 5.0)),
        SeedLotterySpec(31, "HAITI BOLET LOTTERY 9:30 AM", "BL9:30 AM", LotteryCategory.PRINCIPAL, "Todos los días", everyDay(9, 30, 5.0)),
        SeedLotterySpec(32, "KL MD", "KLMD", LotteryCategory.PRINCIPAL, "Todos los días", everyDay(12, 30, 5.0)),
        SeedLotterySpec(33, "KL PM", "KLPM", LotteryCategory.PRINCIPAL, "Todos los días", everyDay(19, 30, 5.0)),
        SeedLotterySpec(34, "LA PRIMERITA", "PMITA", LotteryCategory.PRINCIPAL, "Todos los días", everyDay(22, 0, 0.25)),
        SeedLotterySpec(35, "LA SUERTE AM", "LSRTAM", LotteryCategory.PRINCIPAL, "Todos los días", everyDay(12, 30, 1.0)),
        SeedLotterySpec(36, "LA SUERTE PM", "LSRTPM", LotteryCategory.PRINCIPAL, "Todos los días", everyDay(18, 0, 2.0)),
        SeedLotterySpec(
            id = 37,
            name = "LEIDSA",
            initials = "LD",
            category = LotteryCategory.PRINCIPAL,
            operatingDaysLabel = "Dom 3:55 PM · Lun–Sáb 8:55 PM",
            schedules = listOf(
                ScheduleSpec(listOf(Calendar.SUNDAY), 15, 55, 2.0),
                ScheduleSpec(listOf(Calendar.MONDAY, Calendar.TUESDAY, Calendar.WEDNESDAY), 20, 55, 1.0),
                ScheduleSpec(listOf(Calendar.THURSDAY, Calendar.FRIDAY, Calendar.SATURDAY), 20, 55, 1.0)
            )
        ),
        // LOTEDOM (LTD) is INACTIVA -> Excluded
        SeedLotterySpec(38, "LOTEKA", "LTK", LotteryCategory.PRINCIPAL, "Todos los días", everyDay(20, 0, 6.0)),
        SeedLotterySpec(39, "LOTO5", "LT5", LotteryCategory.PRINCIPAL, "Todos los días", everyDay(19, 0, 0.0)),
        SeedLotterySpec(
            id = 40,
            name = "NACIONAL",
            initials = "NA",
            category = LotteryCategory.PRINCIPAL,
            operatingDaysLabel = "Dom 6:00 PM · Lun–Sáb 8:54 PM",
            schedules = listOf(
                ScheduleSpec(listOf(Calendar.SUNDAY), 18, 0, 2.0),
                ScheduleSpec(DayOfWeekUtil.MON_TO_SAT, 20, 54, 2.0)
            )
        ),
        SeedLotterySpec(41, "NY MD", "NYMD", LotteryCategory.PRINCIPAL, "Todos los días", everyDay(14, 30, 5.0)),
        SeedLotterySpec(42, "NY PM", "NYPM", LotteryCategory.PRINCIPAL, "Todos los días", everyDay(22, 30, 5.0)),
        SeedLotterySpec(
            id = 43,
            name = "PRIMERA MD",
            initials = "PMD",
            category = LotteryCategory.PRINCIPAL,
            operatingDaysLabel = "Mar 12:00 PM · Resto 11:55 AM",
            schedules = listOf(
                ScheduleSpec(DayOfWeekUtil.EXCEPT_TUESDAY, 11, 55, 0.0),
                ScheduleSpec(listOf(Calendar.TUESDAY), 12, 0, 0.0)
            )
        ),
        SeedLotterySpec(44, "PRIMERA PM", "PPM", LotteryCategory.PRINCIPAL, "Todos los días", everyDay(19, 0, 5.0)),
        SeedLotterySpec(45, "PRIMERA QPT MD", "PMD", LotteryCategory.PRINCIPAL, "Todos los días", everyDay(12, 0, 0.0)),
        SeedLotterySpec(46, "PRIMERA QPT PM", "PPM", LotteryCategory.PRINCIPAL, "Todos los días", everyDay(19, 0, 5.0)),
        SeedLotterySpec(47, "REAL", "RL", LotteryCategory.PRINCIPAL, "Todos los días", everyDay(13, 0, 1.0)),
        SeedLotterySpec(48, "SP FLPM-NYPM", "SP FLPM-NYPM", LotteryCategory.SUPER_PALE, "Todos los días", everyDay(21, 25, 5.0)),
        SeedLotterySpec(49, "SP GM-FLMD", "SP GM-FLMD", LotteryCategory.SUPER_PALE, "Todos los días", everyDay(13, 30, 1.0)),
        SeedLotterySpec(50, "SP GM-NN", "SP GM-NN", LotteryCategory.SUPER_PALE, "Todos los días", everyDay(14, 30, 5.0)),
        SeedLotterySpec(51, "SP GM-NYMD", "SP GM-NYMD", LotteryCategory.SUPER_PALE, "Todos los días", everyDay(14, 30, 5.0)),
        SeedLotterySpec(52, "SP GM-SUERTEMD", "SP GM-SUERTEMD", LotteryCategory.SUPER_PALE, "Todos los días", everyDay(12, 30, 5.0)),
        SeedLotterySpec(
            id = 53,
            name = "SP LA SUERTE PM- LEIDSA",
            initials = "SP LA SUERTE PM-LEIDSA",
            category = LotteryCategory.SUPER_PALE,
            operatingDaysLabel = "Dom 4:00 PM · Lun–Sáb 6:00 PM",
            schedules = listOf(
                ScheduleSpec(listOf(Calendar.SUNDAY), 16, 0, 5.0),
                ScheduleSpec(DayOfWeekUtil.MON_TO_SAT, 18, 0, 5.0)
            )
        ),
        SeedLotterySpec(54, "SP LA SUERTE PM-LOTEKA", "SP LASUERTEPM-LTK", LotteryCategory.SUPER_PALE, "Todos los días", everyDay(18, 0, 5.0)),

        // ==================== PAGE 3 (55..69) ====================
        SeedLotterySpec(55, "SP LA SUERTE PM-NACIONAL", "SP LASUERTEPM-NN", LotteryCategory.SUPER_PALE, "Todos los días", everyDay(18, 0, 5.0)),
        SeedLotterySpec(
            id = 56,
            name = "SP LA SUERTE PM-NEW YORK PM",
            initials = "SP LASUERTEPM-NYPM",
            category = LotteryCategory.SUPER_PALE,
            operatingDaysLabel = "Dom, Lun, Mar, Mié, Jue, Sáb",
            schedules = listOf(
                ScheduleSpec(DayOfWeekUtil.EXCEPT_FRIDAY, 18, 0, 5.0)
            )
        ),
        SeedLotterySpec(
            id = 57,
            name = "SP LEIDSA-NACIONAL",
            initials = "SP LEIDSA-NACIONAL",
            category = LotteryCategory.SUPER_PALE,
            operatingDaysLabel = "Dom 4:00 PM · Lun–Sáb 9:00 PM",
            schedules = listOf(
                ScheduleSpec(listOf(Calendar.SUNDAY), 16, 0, 7.0),
                ScheduleSpec(DayOfWeekUtil.MON_TO_SAT, 21, 0, 6.0)
            )
        ),
        SeedLotterySpec(
            id = 58,
            name = "SP LEIDSA-NEW YORK PM",
            initials = "SP LEIDSA-NYPM",
            category = LotteryCategory.SUPER_PALE,
            operatingDaysLabel = "Dom 4:00 PM · Lun–Sáb 9:00 PM",
            schedules = listOf(
                ScheduleSpec(listOf(Calendar.SUNDAY), 16, 0, 6.0),
                ScheduleSpec(DayOfWeekUtil.MON_TO_SAT, 21, 0, 6.0)
            )
        ),
        // SP LOTEDOM-GM is INACTIVA -> Excluded
        SeedLotterySpec(
            id = 59,
            name = "SP LOTEKA-LEIDSA",
            initials = "SP LTK-LDS",
            category = LotteryCategory.SUPER_PALE,
            operatingDaysLabel = "Dom 4:00 PM · Lun–Sáb 8:00 PM",
            schedules = listOf(
                ScheduleSpec(listOf(Calendar.SUNDAY), 16, 0, 5.0),
                ScheduleSpec(DayOfWeekUtil.MON_TO_SAT, 20, 0, 5.0)
            )
        ),
        SeedLotterySpec(
            id = 60,
            name = "SP LOTEKA-NACIONAL NOCHE",
            initials = "SP LTK-NN",
            category = LotteryCategory.SUPER_PALE,
            operatingDaysLabel = "Dom 6:00 PM · Lun–Sáb 7:55 PM",
            schedules = listOf(
                ScheduleSpec(listOf(Calendar.SUNDAY), 18, 0, 5.0),
                ScheduleSpec(DayOfWeekUtil.MON_TO_SAT, 19, 55, 1.0)
            )
        ),
        SeedLotterySpec(61, "SP LOTEKA-NYPM", "SP LOTEKA-NYPM", LotteryCategory.SUPER_PALE, "Todos los días", everyDay(20, 0, 5.0)),
        SeedLotterySpec(
            id = 62,
            name = "SP NACIONAL-NEWYORKPM",
            initials = "SP NACIONAL-NEWYORKPM",
            category = LotteryCategory.SUPER_PALE,
            operatingDaysLabel = "Dom 6:00 PM · Lun–Sáb 8:00 PM",
            schedules = listOf(
                ScheduleSpec(listOf(Calendar.SUNDAY), 18, 0, 5.0),
                ScheduleSpec(DayOfWeekUtil.MON_TO_SAT, 20, 0, 5.0)
            )
        ),
        SeedLotterySpec(63, "SP NYMD-SUERTEMD", "SP NYMD-SUERTEMD", LotteryCategory.SUPER_PALE, "Todos los días", everyDay(12, 30, 5.0)),
        SeedLotterySpec(64, "SP PRIMERA MD GANAMAS", "SP PMRA MD GANAMAS", LotteryCategory.SUPER_PALE, "Todos los días", everyDay(12, 0, 5.0)),
        SeedLotterySpec(65, "SP PRIMERA MD-FLORIDA TARDE", "SP PRIMERA MD-FLORIDA TARDE", LotteryCategory.SUPER_PALE, "Todos los días", everyDay(12, 0, 5.0)),
        SeedLotterySpec(66, "SP PRIMERA MD-LEIDSA", "SP PRIMERA MD-LEIDSA", LotteryCategory.SUPER_PALE, "Todos los días", everyDay(12, 0, 5.0)),
        SeedLotterySpec(67, "SP PRIMERA PM-FLORIDA NOCHE", "SP PRIMERA PM-FLORIDA NOCHE", LotteryCategory.SUPER_PALE, "Todos los días", everyDay(19, 0, 5.0)),
        SeedLotterySpec(68, "SP PRIMERA PM-GM", "SP PPM-GM", LotteryCategory.SUPER_PALE, "Todos los días", everyDay(14, 30, 5.0)),
        SeedLotterySpec(
            id = 69,
            name = "SP PRIMERA PM-LEIDSA",
            initials = "SP PRIMERA PM-LEIDSA",
            category = LotteryCategory.SUPER_PALE,
            operatingDaysLabel = "Dom 3:55 PM · Lun–Sáb 7:00 PM",
            schedules = listOf(
                ScheduleSpec(listOf(Calendar.SUNDAY), 15, 55, 5.0),
                ScheduleSpec(DayOfWeekUtil.MON_TO_SAT, 19, 0, 5.0)
            )
        ),

        // ==================== PAGE 4 (70..85) ====================
        // SP PRIMERA PM-LOTEDOM is INACTIVA -> Excluded
        SeedLotterySpec(70, "SP PRIMERA PM-LOTEKA", "SP PPM-LTK", LotteryCategory.SUPER_PALE, "Todos los días", everyDay(19, 0, 5.0)),
        SeedLotterySpec(71, "SP PRIMERAMD-LA SUERTEMD", "SP PRIMERAMD-LA SUERTEMD", LotteryCategory.SUPER_PALE, "Todos los días", everyDay(12, 0, 5.0)),
        // SP PRIMERAMD-LOTEDOM is INACTIVA -> Excluded
        SeedLotterySpec(72, "SP PRIMERAMD-LOTEKA", "SP PRIMERAMD-LOTEKA", LotteryCategory.SUPER_PALE, "Todos los días", everyDay(12, 0, 5.0)),
        SeedLotterySpec(73, "SP PRIMERAMD-NACIONAL NOCHE", "SP PRIMERAMD-NACIONAL NOCHE", LotteryCategory.SUPER_PALE, "Todos los días", everyDay(12, 0, 5.0)),
        SeedLotterySpec(74, "SP PRIMERAMD-NY TARDE", "SP PRIMERAMD-NY TARDE", LotteryCategory.SUPER_PALE, "Todos los días", everyDay(12, 0, 5.0)),
        SeedLotterySpec(75, "SP PRIMERAMD-PRIMERAPM", "SP PRIMERAMD-PRIMERAPM", LotteryCategory.SUPER_PALE, "Todos los días", everyDay(12, 0, 5.0)),
        SeedLotterySpec(76, "SP PRIMERAPM- NY NOCHE", "SP PRIMERAPM-NY NOCHE", LotteryCategory.SUPER_PALE, "Todos los días", everyDay(19, 0, 5.0)),
        SeedLotterySpec(
            id = 77,
            name = "SP PRIMERAPM-NACIONAL NOCHE",
            initials = "SP PRIMERAPM-NACIONAL NOCHE",
            category = LotteryCategory.SUPER_PALE,
            operatingDaysLabel = "Dom 6:00 PM · Lun–Sáb 7:00 PM",
            schedules = listOf(
                ScheduleSpec(listOf(Calendar.SUNDAY), 18, 0, 5.0),
                ScheduleSpec(DayOfWeekUtil.MON_TO_SAT, 19, 0, 5.0)
            )
        ),
        SeedLotterySpec(78, "SP REAL-FLMD", "SP", LotteryCategory.SUPER_PALE, "Todos los días", everyDay(13, 0, 5.0)),
        SeedLotterySpec(79, "SP REAL-FLPM", "SP REAL-FLPM", LotteryCategory.SUPER_PALE, "Todos los días", everyDay(13, 0, 5.0)),
        SeedLotterySpec(
            id = 80,
            name = "SP REAL-GM",
            initials = "SP REAL-GM",
            category = LotteryCategory.SUPER_PALE,
            operatingDaysLabel = "Todos los días (Lun precierre 1m)",
            schedules = listOf(
                ScheduleSpec(DayOfWeekUtil.EXCEPT_MONDAY, 13, 0, 5.0),
                ScheduleSpec(listOf(Calendar.MONDAY), 13, 0, 1.0)
            )
        ),
        // SP REAL-LOTEDOM is INACTIVA -> Excluded
        SeedLotterySpec(
            id = 81,
            name = "SP REAL-NYMD",
            initials = "SP REAL-NYMD",
            category = LotteryCategory.SUPER_PALE,
            operatingDaysLabel = "Todos los días (Lun precierre 1m)",
            schedules = listOf(
                ScheduleSpec(DayOfWeekUtil.EXCEPT_MONDAY, 13, 0, 5.0),
                ScheduleSpec(listOf(Calendar.MONDAY), 13, 0, 1.0)
            )
        ),
        SeedLotterySpec(
            id = 82,
            name = "SP REAL-NYPM",
            initials = "SP REAL-NYPM",
            category = LotteryCategory.SUPER_PALE,
            operatingDaysLabel = "Todos los días (Lun precierre 1m)",
            schedules = listOf(
                ScheduleSpec(DayOfWeekUtil.EXCEPT_MONDAY, 13, 0, 5.0),
                ScheduleSpec(listOf(Calendar.MONDAY), 13, 0, 1.0)
            )
        ),
        SeedLotterySpec(
            id = 83,
            name = "SP REAL-PRIMERA MD",
            initials = "SP REAL-PRIMERA MD",
            category = LotteryCategory.SUPER_PALE,
            operatingDaysLabel = "Solo Lunes",
            schedules = listOf(
                ScheduleSpec(listOf(Calendar.MONDAY), 12, 0, 5.0)
            )
        ),
        SeedLotterySpec(
            id = 84,
            name = "SP REAL-PRIMERAMD",
            initials = "SP REAL-PRIMERAMD",
            category = LotteryCategory.SUPER_PALE,
            operatingDaysLabel = "Dom, Mar, Mié, Jue, Vie, Sáb",
            schedules = listOf(
                ScheduleSpec(DayOfWeekUtil.EXCEPT_MONDAY, 12, 0, 5.0)
            )
        ),
        SeedLotterySpec(85, "SP REAL-SUERTEMD", "SP REAL-SUERTEMD", LotteryCategory.SUPER_PALE, "Todos los días", everyDay(12, 30, 5.0)),

        // ==================== PAGE 5 (86) ====================
        SeedLotterySpec(
            id = 86,
            name = "SP SUERTE PM-NEW YORK PM",
            initials = "SPSUERTE PM-NYPM",
            category = LotteryCategory.SUPER_PALE,
            operatingDaysLabel = "Solo Viernes",
            schedules = listOf(
                ScheduleSpec(listOf(Calendar.FRIDAY), 18, 0, 5.0)
            )
        )
    )

    fun toLotteryEntities(): List<LotteryEntity> = ACTIVE_LOTTERIES.map { spec ->
        LotteryEntity(
            id = spec.id,
            name = spec.name,
            initials = spec.initials,
            category = spec.category.name,
            operatingDaysLabel = spec.operatingDaysLabel,
            isEnabled = true
        )
    }

    fun toScheduleRuleEntities(): List<LotteryScheduleRuleEntity> {
        val rules = mutableListOf<LotteryScheduleRuleEntity>()
        for (spec in ACTIVE_LOTTERIES) {
            for (schedule in spec.schedules) {
                val (alertHour, alertMinute) = DayOfWeekUtil.computeAlertTime(
                    closeHour = schedule.closeHour,
                    closeMinute = schedule.closeMinute,
                    leadMinutes = 2
                )
                for (day in schedule.days) {
                    rules.add(
                        LotteryScheduleRuleEntity(
                            lotteryId = spec.id,
                            dayOfWeek = day,
                            closeHour = schedule.closeHour,
                            closeMinute = schedule.closeMinute,
                            alertHour = alertHour,
                            alertMinute = alertMinute,
                            precierreMinutes = schedule.precierreMinutes
                        )
                    )
                }
            }
        }
        return rules
    }
}
