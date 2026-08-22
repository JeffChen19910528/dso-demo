package com.demo.demo.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class HomeController {

	@GetMapping("/")
	public String available() {
		return "<html><body><h1>DevSecOps Demo</h1></body></html>";
	}

}
