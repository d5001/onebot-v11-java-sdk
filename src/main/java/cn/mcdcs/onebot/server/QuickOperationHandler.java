package cn.mcdcs.onebot.server;

import cn.mcdcs.onebot.event.OneBotEvent;

/**
 * 根据事件决定要返回的快速操作。
 *
 * <p>返回 {@code null} 或 {@link QuickOperation#none()} 表示不执行任何操作，
 * 服务端会响应 204。</p>
 */
public interface QuickOperationHandler {

    QuickOperation handle(OneBotEvent event);
}
