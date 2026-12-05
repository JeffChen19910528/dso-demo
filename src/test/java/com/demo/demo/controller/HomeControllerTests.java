package com.demo.demo.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class HomeControllerTests {

	@Autowired
	private MockMvc mockMvc;

	@Test
	void rootReturnsWelcomeHtml() throws Exception {
		mockMvc.perform(get("/"))
			.andExpect(status().isOk())
			.andExpect(content().contentType("text/html;charset=UTF-8"))
			.andExpect(content().string("<html><body><h1>DevSecOps Demo</h1></body></html>"));
	}

	@Test
	void matchingEtagReturnsNotModified() throws Exception {
		String etag = mockMvc.perform(get("/"))
			.andReturn().getResponse().getHeader(HttpHeaders.ETAG);

		mockMvc.perform(get("/").header(HttpHeaders.IF_NONE_MATCH, etag))
			.andExpect(status().isNotModified())
			.andExpect(content().string(""));
	}

	@Test
	void responsesCarrySecurityHeaders() throws Exception {
		for (String path : new String[] { "/", "/does-not-exist" }) {
			mockMvc.perform(get(path))
				.andExpect(header().string("X-Content-Type-Options", "nosniff"))
				.andExpect(header().string("X-Frame-Options", "DENY"))
				.andExpect(header().exists("Content-Security-Policy"))
				.andExpect(header().string("Cross-Origin-Resource-Policy", "same-origin"));
		}
	}

	@Test
	void dataRestEndpointsAreNotExposed() throws Exception {
		mockMvc.perform(get("/profile"))
			.andExpect(status().isNotFound());
	}

}
