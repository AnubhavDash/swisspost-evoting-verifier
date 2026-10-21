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
package ch.post.it.evoting.verifier.protocol.setup.consistency;

import static ch.post.it.evoting.evotinglibraries.domain.validations.Validations.hasNoDuplicates;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;

import com.google.common.collect.MoreCollectors;

import ch.post.it.evoting.cryptoprimitives.collection.ImmutableList;
import ch.post.it.evoting.evotinglibraries.domain.configuration.SetupComponentTallyDataPayload;
import ch.post.it.evoting.evotinglibraries.domain.election.ElectionEventContext;
import ch.post.it.evoting.verifier.backend.AbstractVerificationService;
import ch.post.it.evoting.verifier.backend.Category;
import ch.post.it.evoting.verifier.backend.VerificationDefinition;
import ch.post.it.evoting.verifier.backend.VerificationResult;
import ch.post.it.evoting.verifier.backend.event.SetupEvent;
import ch.post.it.evoting.verifier.backend.processor.ResultPublisherService;
import ch.post.it.evoting.verifier.backend.tools.ElectionDataExtractionService;
import ch.post.it.evoting.verifier.backend.tools.TranslationHelper;
import ch.post.it.evoting.verifier.protocol.setup.SetupVerificationSuite;

@Service("verifySetupVerificationCardIdsConsistency")
public class VerifyVerificationCardIdsConsistencyService extends AbstractVerificationService {

	private final ElectionDataExtractionService electionDataExtractionService;

	protected VerifyVerificationCardIdsConsistencyService(
			final ResultPublisherService resultPublisherService,
			final ElectionDataExtractionService electionDataExtractionService) {
		super(resultPublisherService);
		this.electionDataExtractionService = electionDataExtractionService;
	}

	@Override
	public VerificationDefinition getVerificationDefinition() {
		final VerificationDefinition definition = new VerificationDefinition();
		definition.setBlock(SetupVerificationSuite.BLOCK_NAME);
		definition.setCategory(Category.CONSISTENCY);
		definition.setDescription(
				TranslationHelper.getFromResourceBundle(SetupVerificationSuite.RESOURCE_BUNDLE_NAME, "setup.verification307.description"));
		definition.setId("03.07");
		definition.setName("VerifyVerificationCardIdsConsistency");
		definition.addVerifierEvent(SetupEvent.TYPE);
		return definition;
	}

	@Override
	public VerificationResult verify(final Path inputDirectoryPath) {

		if (verifyVerificationCardIdsConsistency(inputDirectoryPath)) {
			return VerificationResult.success(getVerificationDefinition());
		} else {
			return VerificationResult.failure(getVerificationDefinition(),
					TranslationHelper.getFromResourceBundle(SetupVerificationSuite.RESOURCE_BUNDLE_NAME, "setup.verification307.nok.message"));
		}
	}

	@SuppressWarnings("java:S117")
	private boolean verifyVerificationCardIdsConsistency(final Path inputDirectoryPath) {
		// Input.
		final ElectionEventContext electionEventContext = electionDataExtractionService.getElectionEventContext(inputDirectoryPath);
		final ImmutableList<SetupComponentTallyDataPayload> setupComponentTallyDataPayloads = electionDataExtractionService.getSetupComponentTallyDataPayloads(
				inputDirectoryPath).collect(ImmutableList.toImmutableList());

		// Operation.
		final List<String> vc_all = new ArrayList<>();
		for (final SetupComponentTallyDataPayload setupComponentTallyDataPayload : setupComponentTallyDataPayloads) {
			final String vcs = setupComponentTallyDataPayload.getVerificationCardSetId();
			final ImmutableList<String> vc_vcs = setupComponentTallyDataPayload.getVerificationCardIds();

			final int N_E = electionEventContext.verificationCardSetContexts().stream()
					.filter(verificationCardSetContext -> verificationCardSetContext.getVerificationCardSetId().equals(vcs))
					.collect(MoreCollectors.onlyElement())
					.getNumberOfEligibleVoters();

			if (vc_vcs.size() != N_E) {
				return false;
			}

			vc_all.addAll(vc_vcs.asList());
		}

		// Corresponds to the if/else statement of the pseudo-code
		return hasNoDuplicates(ImmutableList.from(vc_all));
	}

}
