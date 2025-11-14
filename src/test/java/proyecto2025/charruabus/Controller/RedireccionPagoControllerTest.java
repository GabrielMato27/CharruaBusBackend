package proyecto2025.charruabus.Controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import proyecto2025.charruabus.Filter.JwtTokenValidatorFilter;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = RedireccionPagoController.class, excludeFilters = {
        @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = JwtTokenValidatorFilter.class)
})
@AutoConfigureMockMvc(addFilters = false)
class RedireccionPagoControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void testPagoExitosoDevuelveHtmlConDeepLink() throws Exception {
        String sessionId = "abc123";

        mockMvc.perform(get("/redirect-pago/exitoso")
                        .param("session_id", sessionId))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.TEXT_HTML))
                .andExpect(content().string(org.hamcrest.Matchers.containsString(
                        "charruabus://pago/exitoso?session_id=" + sessionId
                )));
    }

    @Test
    void testPagoCanceladoDevuelveHtmlConDeepLink() throws Exception {
        String sessionId = "xyz789";

        mockMvc.perform(get("/redirect-pago/cancelado")
                        .param("session_id", sessionId))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.TEXT_HTML))
                .andExpect(content().string(org.hamcrest.Matchers.containsString(
                        "charruabus://pago/cancelado?session_id=" + sessionId
                )));
    }
}
