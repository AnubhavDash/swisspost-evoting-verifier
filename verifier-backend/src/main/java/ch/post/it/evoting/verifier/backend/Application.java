/*
 * (c) Copyright 2026 Swiss Post Ltd.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *    http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package ch.post.it.evoting.verifier.backend;

import static ch.post.it.evoting.evotinglibraries.domain.JarHashLogger.getFingerprintLogMessage;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.security.NoSuchAlgorithmException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.system.ApplicationHome;
import org.springframework.cache.annotation.EnableCaching;

import ch.post.it.evoting.verifier.backend.caching.GqGroupCacheWarmUpProperties;

@EnableCaching
@SpringBootApplication(scanBasePackages = "ch.post.it.evoting.verifier")
@EnableConfigurationProperties(GqGroupCacheWarmUpProperties.class)
public class Application {

	private static final Logger LOGGER = LoggerFactory.getLogger(Application.class);

	static void main(final String[] args) {
		SpringApplication.run(Application.class, args);
		logJarHash();
	}

	private static void logJarHash() {
		final File source = new ApplicationHome(Application.class).getSource();
		if (source == null || source.isDirectory()) {
			LOGGER.warn("Unable to determine application source location. JAR fingerprint will not be logged.");
			return;
		}
		final Path jarPath = source.toPath();

		try {
			final String fingerprintLogMessage = getFingerprintLogMessage(jarPath);
			LOGGER.info(fingerprintLogMessage);
		} catch (final IOException | NoSuchAlgorithmException e) {
			LOGGER.error("Failed to compute JAR Fingerprint.", e);
		}
	}
}
