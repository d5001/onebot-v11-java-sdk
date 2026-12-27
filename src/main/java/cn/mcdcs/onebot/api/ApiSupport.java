package cn.mcdcs.onebot.api;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.reflect.TypeToken;

import cn.mcdcs.onebot.ApiException;
import cn.mcdcs.onebot.OneBotException;
import cn.mcdcs.onebot.TransportException;
import cn.mcdcs.onebot.core.CallOptions;
import cn.mcdcs.onebot.core.OneBotResponse;
import cn.mcdcs.onebot.core.Params;

/**
 * {@link OneBotApi} 默认方法的实现支撑。
 *
 * <p>放在这里而不是接口里，是为了不把工具方法混进对外 API 表面。</p>
 */
public final class ApiSupport {

    private ApiSupport() {
    }

    public static OneBotResponse execute(OneBotApi api, String action, Params params) {
        return execute(api, action, params, CallOptions.DEFAULT);
    }

    public static OneBotResponse execute(OneBotApi api, String action, Params params, CallOptions options) {
        if (api == null) {
            throw new IllegalStateException("OneBotApi 为 null");
        }
        CallOptions effective = options == null ? CallOptions.DEFAULT : options;
        JsonObject json = params == null || params.isEmpty() ? null : params.toJson();

        OneBotResponse response;
        try {
            response = api.call(action, json, effective);
        } catch (OneBotException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new TransportException("调用 " + action + " 时发生未预期错误", e);
        }

        if (response == null) {
            throw new TransportException("调用 " + action + " 返回了 null 响应");
        }
        if (!response.isSuccess()) {
            throw new ApiException(action, response.getStatus().getValue(),
                    response.getRetcode(), response.getData());
        }
        return response;
    }

    /** 取 {@code data} 反序列化后的对象。 */
    public static <T> T data(OneBotResponse response, TypeToken<T> type) {
        return response.getData(type);
    }

    /** 取 {@code data.message_id}，用于所有发送类接口。 */
    public static long messageId(OneBotResponse response) {
        return response.getDataFieldAsLong("message_id", -1L);
    }

    public static String stringField(OneBotResponse response, String name) {
        JsonElement element = response.getDataField(name);
        if (element == null || element.isJsonNull() || !element.isJsonPrimitive()) {
            return null;
        }
        return element.getAsString();
    }

    public static int intField(OneBotResponse response, String name, int defaultValue) {
        JsonElement element = response.getDataField(name);
        if (element == null || element.isJsonNull() || !element.isJsonPrimitive()) {
            return defaultValue;
        }
        try {
            return element.getAsInt();
        } catch (RuntimeException e) {
            return defaultValue;
        }
    }
}
