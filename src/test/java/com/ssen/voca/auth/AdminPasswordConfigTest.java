package com.ssen.voca.auth;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

// 관리자 공통 비밀번호(ADMIN_PASSWORD)가 비어 있으면 관리자 로그인을 받지 않고, 너무 짧으면 서버가 뜨지 않는다.
@SpringBootTest(properties = "app.auth.admin-password=")
@AutoConfigureMockMvc
class AdminPasswordConfigTest {

	@Autowired
	private MockMvc mockMvc;

	@Test
	void adminLoginIsUnavailableWithoutAConfiguredPassword() throws Exception {
		mockMvc.perform(post("/api/auth/admin-login")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"name\":\"테스트교사\",\"phoneLast4\":\"0000\",\"adminPassword\":\"anything-long\"}"))
				.andExpect(status().isServiceUnavailable())
				.andExpect(jsonPath("$.message").value("관리자 로그인이 아직 설정되지 않았어요."));
	}

	@Test
	void aPasswordShorterThanEightCharactersStopsStartup() {
		assertThatThrownBy(() -> new AuthService(null, null, null, null, 100, "short"))
				.isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("8자 이상");
	}
}
