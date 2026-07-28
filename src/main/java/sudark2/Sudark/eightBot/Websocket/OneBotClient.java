package sudark2.Sudark.eightBot.Websocket;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.java_websocket.client.WebSocketClient;
import org.java_websocket.handshake.ServerHandshake;
import sudark2.Sudark.eightBot.BotLogic.BotEventHandler;
import sudark2.Sudark.eightBot.Utils.MsgPraser;

import java.net.URI;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class OneBotClient extends WebSocketClient {

    private final String groupId;
    private final Logger logger;
    private final ScheduledExecutorService reconnectExecutor;
    private final AtomicBoolean reconnectPending = new AtomicBoolean();
    private volatile BotEventHandler eventHandler;
    private volatile boolean shuttingDown;

    public OneBotClient(URI serverUri, String groupId, Logger logger) {
        super(serverUri);
        this.groupId = groupId;
        this.logger = logger;
        reconnectExecutor = Executors.newSingleThreadScheduledExecutor(task -> {
            Thread thread = new Thread(task, "EightBot-WebSocket-Reconnect");
            thread.setDaemon(true);
            return thread;
        });
    }

    public void setEventHandler(BotEventHandler eventHandler) {
        this.eventHandler = eventHandler;
    }

    public void start() {
        try {
            connect();
        } catch (RuntimeException exception) {
            logger.log(Level.WARNING, "无法启动 WebSocket 连接", exception);
            scheduleReconnect();
        }
    }

    public void shutdown() {
        shuttingDown = true;
        reconnectExecutor.shutdownNow();
        try {
            close();
        } catch (RuntimeException exception) {
            logger.log(Level.WARNING, "关闭 WebSocket 时出现错误", exception);
        }
    }

    public boolean sendGroup(String message) {
        JsonObject params = new JsonObject();
        params.addProperty("group_id", Long.parseLong(groupId));
        params.addProperty("message", message);
        params.addProperty("auto_escape", true);
        return sendAction("send_group_msg", params);
    }

    public boolean sendPrivate(String qq, String message) {
        if (qq == null || !qq.matches("[0-9]+")) return false;
        JsonObject params = new JsonObject();
        params.addProperty("user_id", Long.parseLong(qq));
        params.addProperty("message", message);
        params.addProperty("auto_escape", true);
        return sendAction("send_private_msg", params);
    }

    public boolean setGroupMute(boolean enabled) {
        JsonObject params = new JsonObject();
        params.addProperty("group_id", Long.parseLong(groupId));
        params.addProperty("enable", enabled);
        return sendAction("set_group_whole_ban", params);
    }

    private boolean sendAction(String action, JsonObject params) {
        if (!isOpen()) return false;
        JsonObject request = new JsonObject();
        request.addProperty("action", action);
        request.add("params", params);
        try {
            send(request.toString());
            return true;
        } catch (RuntimeException exception) {
            logger.log(Level.WARNING, "发送 OneBot 请求失败: " + action, exception);
            return false;
        }
    }

    @Override
    public void onOpen(ServerHandshake handshake) {
        reconnectPending.set(false);
        logger.info("已连接机器人 | Bot Connected");
    }

    @Override
    public void onMessage(String payload) {
        try {
            route(JsonParser.parseString(payload).getAsJsonObject());
        } catch (RuntimeException exception) {
            logger.log(Level.WARNING, "忽略无法解析的 OneBot 事件", exception);
        }
    }

    private void route(JsonObject json) {
        BotEventHandler handler = eventHandler;
        if (handler == null) return;
        String postType = text(json, "post_type");
        String messageType = text(json, "message_type");

        if ("message".equals(postType) && "group".equals(messageType)
                && groupId.equals(text(json, "group_id"))) {
            JsonObject sender = object(json, "sender");
            String qq = text(json, "user_id");
            String name = text(sender, "card");
            if (name.isBlank()) name = text(sender, "nickname");
            handler.handleGroupMessage(qq, name.isBlank() ? qq : name, readMessage(json));
            return;
        }

        if ("notice".equals(postType) && "group_decrease".equals(text(json, "notice_type"))
                && groupId.equals(text(json, "group_id"))) {
            handler.handleDeparture(text(json, "user_id"));
            return;
        }

        if ("message".equals(postType) && "private".equals(messageType)) {
            handler.handlePrivateMessage(text(json, "user_id"), readMessage(json));
        }
    }

    private String readMessage(JsonObject json) {
        JsonElement message = json.get("message");
        if (message != null && message.isJsonArray()) {
            return MsgPraser.translate(message.getAsJsonArray());
        }
        String raw = text(json, "raw_message");
        return raw.isEmpty() && message != null && !message.isJsonNull() ? message.getAsString() : raw;
    }

    private JsonObject object(JsonObject json, String key) {
        JsonElement value = json.get(key);
        return value != null && value.isJsonObject() ? value.getAsJsonObject() : null;
    }

    private String text(JsonObject json, String key) {
        if (json == null || !json.has(key) || json.get(key).isJsonNull()) return "";
        return json.get(key).getAsString();
    }

    @Override
    public void onClose(int code, String reason, boolean remote) {
        if (!shuttingDown) {
            logger.warning("WebSocket 已断开，5 秒后尝试重连: " + reason);
            scheduleReconnect();
        }
    }

    @Override
    public void onError(Exception exception) {
        logger.log(Level.WARNING, "WebSocket 发生错误", exception);
    }

    private void scheduleReconnect() {
        if (shuttingDown || !reconnectPending.compareAndSet(false, true)) return;
        try {
            reconnectExecutor.schedule(() -> {
                reconnectPending.set(false);
                if (shuttingDown || isOpen()) return;
                try {
                    reconnect();
                } catch (RuntimeException exception) {
                    logger.log(Level.WARNING, "WebSocket 重连失败", exception);
                    scheduleReconnect();
                }
            }, 5, TimeUnit.SECONDS);
        } catch (RejectedExecutionException exception) {
            reconnectPending.set(false);
        }
    }
}
