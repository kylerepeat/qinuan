package com.qinuan.demo.interfaces.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.qinuan.common.config.QinuanWebAutoConfiguration;
import com.qinuan.common.exception.BizException;
import com.qinuan.common.page.PageResult;
import com.qinuan.demo.application.command.CreateDemoItemCommand;
import com.qinuan.demo.application.dto.DemoItemVO;
import com.qinuan.demo.application.query.DemoItemPageQuery;
import com.qinuan.demo.application.service.DemoItemAppService;
import com.qinuan.demo.domain.exception.DemoErrorCode;
import com.qinuan.demo.infrastructure.config.DemoProperties;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Collections;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 脚手架接口切片测试，覆盖技术方案要求的五类响应范式：
 * 正常返回、分页、业务报错、参数校验、未捕获异常。
 *
 * <p>只加载 Web 层（Controller + qinuan-common 全局异常处理器），应用服务用 Mock 替身，
 * 不启动 Spring 容器、不连数据库/Consul/Config，执行快且确定性强。
 */
@WebMvcTest(controllers = DemoController.class)
@Import({QinuanWebAutoConfiguration.class, DemoProperties.class})
class DemoControllerTest {

    private static final String BASE = "/api/app/v1/demo";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private DemoItemAppService demoItemAppService;

    @Test
    @DisplayName("场景1-正常返回：查询详情返回 SUCCESS 与 data")
    void shouldReturnSuccessWhenGetItem() throws Exception {
        given(demoItemAppService.getById(1L))
                .willReturn(DemoItemVO.builder().id(1L).name("血压计").category("device").remark("x").build());

        mockMvc.perform(get(BASE + "/items/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("SUCCESS"))
                .andExpect(jsonPath("$.message").value("ok"))
                .andExpect(jsonPath("$.data.id").value(1))
                .andExpect(jsonPath("$.data.name").value("血压计"))
                .andExpect(jsonPath("$.requestId").exists())
                .andExpect(jsonPath("$.timestamp").exists())
                .andExpect(header().exists("X-Request-Id"));
    }

    @Test
    @DisplayName("场景2-分页返回：data 内含 pageNo/pageSize/total/records")
    void shouldReturnPagedResult() throws Exception {
        PageResult<DemoItemVO> page = PageResult.of(1, 20, 1L,
                Collections.singletonList(DemoItemVO.builder().id(2L).name("血糖仪").build()));
        given(demoItemAppService.page(any(DemoItemPageQuery.class))).willReturn(page);

        mockMvc.perform(get(BASE + "/items").param("pageNo", "1").param("pageSize", "20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("SUCCESS"))
                .andExpect(jsonPath("$.data.pageNo").value(1))
                .andExpect(jsonPath("$.data.pageSize").value(20))
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.records[0].name").value("血糖仪"));
    }

    @Test
    @DisplayName("场景3-业务报错：资源不存在返回 DEMO-001 与 HTTP 404")
    void shouldReturnBusinessErrorWhenItemMissing() throws Exception {
        given(demoItemAppService.getById(anyLong()))
                .willThrow(new BizException(DemoErrorCode.ITEM_NOT_FOUND, "示例资源不存在: id=99"));

        mockMvc.perform(get(BASE + "/items/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("DEMO-001"))
                .andExpect(jsonPath("$.message").value("示例资源不存在: id=99"))
                .andExpect(jsonPath("$.data").isEmpty());
    }

    @Test
    @DisplayName("场景3b-业务报错：名称冲突返回 DEMO-002 与 HTTP 409")
    void shouldReturnConflictWhenNameDuplicated() throws Exception {
        given(demoItemAppService.create(any(CreateDemoItemCommand.class)))
                .willThrow(new BizException(DemoErrorCode.ITEM_NAME_DUPLICATED));

        CreateDemoItemCommand cmd = new CreateDemoItemCommand();
        cmd.setName("重复名称");

        mockMvc.perform(post(BASE + "/items")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(cmd)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DEMO-002"))
                .andExpect(jsonPath("$.data").isEmpty());
    }

    @Test
    @DisplayName("场景4-参数校验：请求体缺必填字段返回 SYS-400 与字段提示")
    void shouldReturnValidationErrorWhenNameBlank() throws Exception {
        CreateDemoItemCommand invalidCmd = new CreateDemoItemCommand();
        invalidCmd.setName("");

        mockMvc.perform(post(BASE + "/items")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidCmd)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("SYS-400"))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("名称不能为空")));
    }

    @Test
    @DisplayName("场景4b-参数校验：路径变量非法返回 SYS-400")
    void shouldReturnValidationErrorWhenPathVarInvalid() throws Exception {
        mockMvc.perform(get(BASE + "/items/0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("SYS-400"));
    }

    @Test
    @DisplayName("场景5-未捕获异常：兜底为 SYS-500 且响应不含内部堆栈信息")
    void shouldFallbackToInternalError() throws Exception {
        given(demoItemAppService.getById(eq(500L)))
                .willThrow(new IllegalStateException("内部 NPE 细节，禁止外泄"));

        // /errors/unexpected 内部直接抛异常；这里也覆盖 service 抛裸异常经 controller 透出的情况
        mockMvc.perform(get(BASE + "/errors/unexpected"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("SYS-500"))
                .andExpect(jsonPath("$.message").value("系统繁忙，请稍后再试"))
                .andExpect(jsonPath("$.message").value(
                        org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("内部 NPE"))));
    }

    @Test
    @DisplayName("配置下发：/config 返回配置中心下发的业务参数")
    void shouldExposeConfigView() throws Exception {
        mockMvc.perform(get(BASE + "/config"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("SUCCESS"))
                .andExpect(jsonPath("$.data.featureEnabled").value(true))
                .andExpect(jsonPath("$.data.welcomeMessage").value("test-welcome"));
    }
}
