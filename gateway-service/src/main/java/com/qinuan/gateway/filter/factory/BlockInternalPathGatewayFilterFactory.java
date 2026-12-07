package com.qinuan.gateway.filter.factory;

import com.qinuan.gateway.error.GatewayErrorCode;
import com.qinuan.gateway.support.GatewayResponseWriter;
import org.springframework.cloud.gateway.filter.GatewayFilter;
import org.springframework.cloud.gateway.filter.factory.AbstractGatewayFilterFactory;
import org.springframework.stereotype.Component;

/**
 * 内部接口封锁过滤器工厂。
 *
 * <p>背景：Spring Cloud Gateway 的 {@code GlobalFilter} 仅在请求匹配到路由后才进入过滤链，
 * 未匹配路径由框架直接 404，无法保证 {@code /internal/**} 的拒绝行为稳定。
 * 因此在路由表中为内部前缀声明一条专用路由并挂载本过滤器，确保任何外部访问都返回 403 GW-406，
 * 鉴权过滤器中的同名校验作为双保险保留。
 *
 * <p>用法（配置）：
 * <pre>
 * - id: block-internal
 *   uri: no://op
 *   predicates:
 *     - Path=/internal/**
 *   filters:
 *     - BlockInternal
 * </pre>
 */
@Component
public class BlockInternalPathGatewayFilterFactory extends AbstractGatewayFilterFactory<Object> {

    private final GatewayResponseWriter responseWriter;

    public BlockInternalPathGatewayFilterFactory(GatewayResponseWriter responseWriter) {
        super(Object.class);
        this.responseWriter = responseWriter;
    }

    @Override
    public GatewayFilter apply(Object config) {
        return (exchange, chain) ->
                responseWriter.writeError(exchange, GatewayErrorCode.INTERNAL_PATH_BLOCKED);
    }

    @Override
    public String name() {
        return "BlockInternal";
    }
}
