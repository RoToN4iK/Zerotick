package me.roton.zerotick.meta;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(MetaController.class)
@AutoConfigureMockMvc(addFilters = false)
public class MetaControllerTest {

    @Autowired
    MockMvc mockMvc;

    @Test
    void returnsNameAndDevVersionWithoutBuildInfo() throws Exception {
        mockMvc.perform(get("/api/meta"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.name").value("Zerotick"))
            .andExpect(jsonPath("$.version").value("dev"));
    }
}
