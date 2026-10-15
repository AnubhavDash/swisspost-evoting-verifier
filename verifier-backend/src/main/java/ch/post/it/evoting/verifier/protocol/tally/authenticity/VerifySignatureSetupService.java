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
package ch.post.it.evoting.verifier.protocol.tally.authenticity;

import java.nio.file.Path;
import java.util.function.Function;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.google.common.annotations.VisibleForTesting;

import ch.post.it.evoting.cryptoprimitives.collection.ImmutableList;
import ch.post.it.evoting.verifier.backend.AbstractVerificationService;
import ch.post.it.evoting.verifier.backend.Category;
import ch.post.it.evoting.verifier.backend.Language;
import ch.post.it.evoting.verifier.backend.VerificationDefinition;
import ch.post.it.evoting.verifier.backend.VerificationResult;
import ch.post.it.evoting.verifier.backend.event.TallyEvent;
import ch.post.it.evoting.verifier.backend.processor.ResultPublisherService;
import ch.post.it.evoting.verifier.backend.tools.TranslationHelper;
import ch.post.it.evoting.verifier.protocol.setup.authenticity.VerifySignatureCantonConfigService;
import ch.post.it.evoting.verifier.protocol.setup.authenticity.VerifySignatureControlComponentPublicKeysService;
import ch.post.it.evoting.verifier.protocol.setup.authenticity.VerifySignatureElectionEventContextService;
import ch.post.it.evoting.verifier.protocol.setup.authenticity.VerifySignatureSetupComponentPublicKeysService;
import ch.post.it.evoting.verifier.protocol.setup.authenticity.VerifySignatureSetupComponentTallyDataService;
import ch.post.it.evoting.verifier.protocol.tally.TallyVerificationSuite;

@Service
public class VerifySignatureSetupService extends AbstractVerificationService {

	private static final Logger LOGGER = LoggerFactory.getLogger(VerifySignatureSetupService.class);

	private final VerifySignatureCantonConfigService verifySignatureCantonConfigService;
	private final VerifySignatureSetupComponentPublicKeysService verifySignatureSetupComponentPublicKeysService;
	private final VerifySignatureControlComponentPublicKeysService verifySignatureControlComponentPublicKeysService;
	private final VerifySignatureSetupComponentTallyDataService verifySignatureSetupComponentTallyDataService;
	private final VerifySignatureElectionEventContextService verifySignatureElectionEventContextService;

	protected VerifySignatureSetupService(
			final ResultPublisherService resultPublisherService,
			final VerifySignatureCantonConfigService verifySignatureCantonConfigService,
			final VerifySignatureSetupComponentPublicKeysService verifySignatureSetupComponentPublicKeysService,
			final VerifySignatureControlComponentPublicKeysService verifySignatureControlComponentPublicKeysService,
			final VerifySignatureSetupComponentTallyDataService verifySignatureSetupComponentTallyDataService,
			final VerifySignatureElectionEventContextService verifySignatureElectionEventContextService) {
		super(resultPublisherService);
		this.verifySignatureCantonConfigService = verifySignatureCantonConfigService;
		this.verifySignatureSetupComponentPublicKeysService = verifySignatureSetupComponentPublicKeysService;
		this.verifySignatureControlComponentPublicKeysService = verifySignatureControlComponentPublicKeysService;
		this.verifySignatureSetupComponentTallyDataService = verifySignatureSetupComponentTallyDataService;
		this.verifySignatureElectionEventContextService = verifySignatureElectionEventContextService;
	}

	@Override
	public VerificationDefinition getVerificationDefinition() {
		final VerificationDefinition definition = new VerificationDefinition();
		definition.setBlock(TallyVerificationSuite.BLOCK_NAME);
		definition.setCategory(Category.AUTHENTICITY);
		definition.setDescription(
				TranslationHelper.getFromResourceBundle(TallyVerificationSuite.RESOURCE_BUNDLE_NAME, "tally.verification706.description"));
		definition.setId("07.06");
		definition.setName("VerifySignatureSetup");
		definition.addVerifierEvent(TallyEvent.TYPE);
		return definition;
	}

	@Override
	public VerificationResult verify(final Path inputDirectoryPath) {

		final boolean verified = verifySignatureSetup(inputDirectoryPath);

		if (verified) {
			return VerificationResult.success(getVerificationDefinition());
		} else {
			return VerificationResult.failure(getVerificationDefinition(),
					TranslationHelper.getFromResourceBundle(TallyVerificationSuite.RESOURCE_BUNDLE_NAME, "tally.verification706.nok.message"));
		}
	}

	@VisibleForTesting
	boolean verifySignatureSetup(final Path inputDirectoryPath) {

		// Operation.
		final ImmutableList<Function<Path, VerificationResult>> verifications = ImmutableList.of(
				verifySignatureCantonConfigService::verify,
				verifySignatureSetupComponentPublicKeysService::verify,
				verifySignatureControlComponentPublicKeysService::verify,
				verifySignatureSetupComponentTallyDataService::verify,
				verifySignatureElectionEventContextService::verify
		);

		return verifications.stream()
				.map(verification -> verification.apply(inputDirectoryPath))
				.map(verificationResult -> {
					final boolean isVerified = verificationResult.isVerified();
					if (!isVerified) {
						LOGGER.error(verificationResult.getMessage().get(Language.EN));
					}
					return isVerified;
				})
				.reduce(Boolean::logicalAnd)
				.orElse(Boolean.FALSE);
	}
}

