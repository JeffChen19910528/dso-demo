package com.demo.demo.controller;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.util.StreamUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class HomeController {

	private final String homePage;

	// Read once at startup: requests are served from memory, and a missing file fails fast.
	public HomeController(@Value("classpath:pages/home.html") Resource page) throws IOException {
		try (InputStream in = page.getInputStream()) {
			this.homePage = StreamUtils.copyToString(in, StandardCharsets.UTF_8);
		}
	}

	@GetMapping("/")
	public String available() {
		return homePage;
	}

}
