package sudark2.Sudark.eightBot.Utils;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

public final class MsgPraser {

    private MsgPraser() { }

    public static String translate(JsonArray message) {
        StringBuilder result = new StringBuilder();
        for (JsonElement element : message) {
            try {
                JsonObject segment = element.getAsJsonObject();
                JsonObject data = segment.has("data") && segment.get("data").isJsonObject()
                        ? segment.getAsJsonObject("data") : null;
                String type = text(segment, "type", "");
                switch (type) {
                    case "text" -> result.append(text(data, "text", ""));
                    case "face" -> result.append("[表情]");
                    case "image" -> result.append("[图片]");
                    case "at" -> result.append("[@")
                            .append(text(data, "name", text(data, "qq", "未知"))).append("]");
                    case "reply" -> result.append("[回复]");
                    case "video" -> result.append("[视频]");
                    default -> result.append("[未知消息]");
                }
            } catch (RuntimeException exception) {
                result.append("[未知消息]");
            }
        }
        return result.toString();
    }

    private static String text(JsonObject object, String key, String fallback) {
        if (object == null || !object.has(key) || object.get(key).isJsonNull()) return fallback;
        return object.get(key).getAsString();
    }
}
