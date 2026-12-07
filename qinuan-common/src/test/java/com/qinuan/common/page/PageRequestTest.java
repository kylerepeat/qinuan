package com.qinuan.common.page;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 分页入参边界与归一化逻辑测试。
 */
class PageRequestTest {

    @Test
    void shouldUseDefaultsWhenNull() {
        PageRequest request = new PageRequest();
        assertThat(request.safePageNo()).isEqualTo(1);
        assertThat(request.safePageSize()).isEqualTo(20);
        assertThat(request.offset()).isZero();
    }

    @Test
    void shouldCalculateOffset() {
        PageRequest request = new PageRequest(3, 20);
        assertThat(request.offset()).isEqualTo(40L);
    }

    @Test
    void shouldClampPageSizeToMax() {
        PageRequest request = new PageRequest(1, 500);
        assertThat(request.safePageSize()).isEqualTo(PageRequest.MAX_PAGE_SIZE);
    }
}
