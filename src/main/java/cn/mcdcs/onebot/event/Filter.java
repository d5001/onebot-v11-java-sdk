package cn.mcdcs.onebot.event;

/**
 * 事件过滤器，配合 {@link EventBus#on(Class, Filter, java.util.function.Consumer)} 使用。
 */
public interface Filter {

    boolean test(OneBotEvent event);

    /** 逻辑与。 */
    default Filter and(final Filter other) {
        final Filter self = this;
        return new Filter() {
            @Override
            public boolean test(OneBotEvent event) {
                return self.test(event) && other.test(event);
            }
        };
    }

    /** 逻辑或。 */
    default Filter or(final Filter other) {
        final Filter self = this;
        return new Filter() {
            @Override
            public boolean test(OneBotEvent event) {
                return self.test(event) || other.test(event);
            }
        };
    }

    /** 逻辑非。 */
    default Filter negate() {
        final Filter self = this;
        return new Filter() {
            @Override
            public boolean test(OneBotEvent event) {
                return !self.test(event);
            }
        };
    }
}
