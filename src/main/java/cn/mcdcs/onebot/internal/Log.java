package cn.mcdcs.onebot.internal;

import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * 极薄的日志封装，默认走 {@link java.util.logging}。
 *
 * <p>库本身不绑定任何日志实现，使用者若需要接入 SLF4J / Logback，
 * 只需通过 {@code BotBuilder.logger(...)} 注入即可，或在 JVM 层调整
 * {@code cn.mcdcs.onebot} 这个 Logger 的级别。</p>
 */
public final class Log {

    private static final Logger LOGGER = Logger.getLogger("cn.mcdcs.onebot");

    private Log() {
    }

    public static Logger getLogger() {
        return LOGGER;
    }

    public static void debug(String message) {
        LOGGER.log(Level.FINE, message);
    }

    public static void debug(String message, Throwable t) {
        LOGGER.log(Level.FINE, message, t);
    }

    public static void info(String message) {
        LOGGER.log(Level.INFO, message);
    }

    public static void warn(String message) {
        LOGGER.log(Level.WARNING, message);
    }

    public static void warn(String message, Throwable t) {
        LOGGER.log(Level.WARNING, message, t);
    }

    public static void error(String message, Throwable t) {
        LOGGER.log(Level.SEVERE, message, t);
    }
}
