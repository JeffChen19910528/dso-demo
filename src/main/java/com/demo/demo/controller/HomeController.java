package com.demo.demo.controller;

import java.nio.charset.StandardCharsets;

import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.DigestUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class HomeController {

	private static final MediaType HTML_UTF8 = new MediaType(MediaType.TEXT_HTML, StandardCharsets.UTF_8);

	// The page never changes at runtime, so encode and hash it once instead of per request.
	private static final byte[] PAGE =
			"<html><body><h1>DevSecOps Demo</h1></body></html>".getBytes(StandardCharsets.UTF_8);

	private static final String ETAG = "\"" + DigestUtils.md5DigestAsHex(PAGE) + "\"";

	/** Spring answers 304 Not Modified without a body when the client already holds {@link #ETAG}. */
	@GetMapping("/")
	public ResponseEntity<byte[]> available() {
		return ResponseEntity.ok()
				.contentType(HTML_UTF8)
				.cacheControl(CacheControl.noCache())
				.eTag(ETAG)
				.body(PAGE.clone());
	}

}
