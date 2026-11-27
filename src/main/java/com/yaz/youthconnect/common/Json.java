package com.yaz.youthconnect.common;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;

/** Value formatting identical to DRF / Python output. */
public final class Json {

    private static final DateTimeFormatter BASE = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");
    private static final DateTimeFormatter PY_STR = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter HM = DateTimeFormatter.ofPattern("HH:mm");

    private Json() {
    }

    /** DRF DateTimeField: "2024-05-01T10:20:30.123456Z" (microseconds only when non-zero). */
    public static String dt(Instant instant) {
        if (instant == null) {
            return null;
        }
        OffsetDateTime o = instant.atOffset(ZoneOffset.UTC);
        int micros = o.getNano() / 1000;
        String base = o.truncatedTo(ChronoUnit.SECONDS).format(BASE);
        return micros == 0 ? base + "Z" : base + "." + String.format("%06d", micros) + "Z";
    }

    /** Python str(datetime) with UTC tz, e.g. "2024-05-01 10:20:30.123456+00:00" (used in CSV export). */
    public static String pyStr(Instant instant) {
        if (instant == null) {
            return "";
        }
        OffsetDateTime o = instant.atOffset(ZoneOffset.UTC);
        int micros = o.getNano() / 1000;
        String base = o.truncatedTo(ChronoUnit.SECONDS).format(PY_STR);
        return (micros == 0 ? base : base + "." + String.format("%06d", micros)) + "+00:00";
    }

    public static String date(LocalDate date) {
        return date == null ? null : date.toString();
    }

    /** TimeField(format='%H:%M'). */
    public static String hm(LocalTime time) {
        return time == null ? null : time.format(HM);
    }

    /** DRF TimeField default output (Python isoformat), e.g. "08:30:00". */
    public static String time(LocalTime time) {
        if (time == null) {
            return null;
        }
        String base = String.format("%02d:%02d:%02d", time.getHour(), time.getMinute(), time.getSecond());
        int micros = time.getNano() / 1000;
        return micros == 0 ? base : base + "." + String.format("%06d", micros);
    }

    /** DRF DecimalField: string quantized to decimal_places, e.g. "12.34567800". */
    public static String decimal(BigDecimal value, int decimalPlaces) {
        return value == null ? null : value.setScale(decimalPlaces, RoundingMode.HALF_EVEN).toPlainString();
    }

    /** Python json encoding of a raw Decimal inside a plain dict (DRF encoder uses float). */
    public static Double decimalAsFloat(BigDecimal value) {
        return value == null ? null : value.doubleValue();
    }
}
