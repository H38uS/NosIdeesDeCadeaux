package com.mosioj.ideescadeaux.core.utils.date;

import com.google.gson.*;

import java.lang.reflect.Type;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class LocalDateTimeAdapter implements JsonSerializer<LocalDateTime>, JsonDeserializer<LocalDateTime> {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ISO_LOCAL_DATE_TIME;

    @Override
    public JsonElement serialize(LocalDateTime src, Type typeOfSrc, JsonSerializationContext context) {
        return src == null ? JsonNull.INSTANCE : new JsonPrimitive(src.format(FMT));
    }

    @Override
    public LocalDateTime deserialize(JsonElement json, Type typeOfT, JsonDeserializationContext context)
            throws JsonParseException {
        if (json == null || json.isJsonNull()) {
            return null;
        }
        if (json.isJsonPrimitive()) {
            return LocalDateTime.parse(json.getAsString(), FMT);
        }
        // Ancien format Gson réflexion : {"date":"2017-05-21","time":{...}}
        if (json.isJsonObject()) {
            var obj = json.getAsJsonObject();
            if (obj.has("date") && obj.has("time")) {
                LocalDate date = LocalDate.parse(obj.get("date").getAsString());
                var time = obj.getAsJsonObject("time");
                return LocalDateTime.of(
                        date,
                        java.time.LocalTime.of(
                                time.get("hour").getAsInt(),
                                time.get("minute").getAsInt(),
                                time.has("second") ? time.get("second").getAsInt() : 0,
                                time.has("nano") ? time.get("nano").getAsInt() : 0));
            }
        }
        throw new JsonParseException("Unsupported LocalDateTime: " + json);
    }
}