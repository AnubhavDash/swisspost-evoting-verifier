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
package ch.post.it.evoting.verifier.protocol;

import static ch.post.it.evoting.cryptoprimitives.collection.ImmutableList.toImmutableList;
import static ch.post.it.evoting.cryptoprimitives.collection.ImmutableSet.toImmutableSet;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.Collection;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Pattern;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cache.CacheManager;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import ch.post.it.evoting.cryptoprimitives.collection.ImmutableList;
import ch.post.it.evoting.cryptoprimitives.collection.ImmutableSet;
import ch.post.it.evoting.verifier.backend.AbstractVerificationService;
import ch.post.it.evoting.verifier.backend.Application;
import ch.post.it.evoting.verifier.backend.VerificationDefinition;
import ch.post.it.evoting.verifier.backend.dto.Verification;
import ch.post.it.evoting.verifier.backend.processor.VerifierProcessor;

@SpringBootTest(classes = Application.class)
@ActiveProfiles("test")
@DisplayName("VerificationIdCoherence with")
class VerificationIdCoherenceTest {

	@MockitoBean
	private CacheManager cacheManager;

	@Autowired
	ApplicationContext applicationContext;
	@Autowired
	VerifierProcessor verifierProcessor;

	@Test
	@DisplayName("verification ids of all registered verifications in the expected format is successful")
	void validateIdFormat() {
		final Pattern idPattern = Pattern.compile("^\\d{1,2}\\.\\d{2}$");
		final Collection<AbstractVerificationService> verificationBeans = applicationContext.getBeansOfType(AbstractVerificationService.class).values();

		final ImmutableSet<String> invalidIds = verificationBeans.stream()
				.map(AbstractVerificationService::getVerificationDefinition)
				.map(VerificationDefinition::getId)
				.filter(id -> !idPattern.matcher(id).matches())
				.collect(toImmutableSet());

		assertThat(invalidIds).isEmpty();
	}

	@Test
	@DisplayName("unique verification ids across all registered verifications is successful")
	void validateIdsUnique() {
		final Set<String> state = new HashSet<>();
		final Collection<AbstractVerificationService> verificationBeans = applicationContext.getBeansOfType(AbstractVerificationService.class).values();

		final ImmutableSet<String> duplicates = verificationBeans.stream()
				.map(AbstractVerificationService::getVerificationDefinition)
				.map(VerificationDefinition::getId)
				.filter(id -> !state.add(id))
				.collect(toImmutableSet());

		assertThat(duplicates).isEmpty();
	}

	@Test
	@DisplayName("verifications returned by the processor sorted by id is successful")
	void validateSortingIsCorrect() {
		final ImmutableList<Double> idsAsDoubles = verifierProcessor.getVerifications("").stream()
				.map(Verification::getVerificationId)
				.map(Double::valueOf)
				.collect(toImmutableList());
		final ImmutableList<Double> expected = idsAsDoubles.stream()
				.sorted()
				.collect(toImmutableList());

		assertThat(idsAsDoubles).containsExactlyElementsOf(expected);
	}
}
