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
package ch.post.it.evoting.verifier.backend.verifications.tally.evidence;

import static ch.post.it.evoting.cryptoprimitives.collection.ImmutableMap.toImmutableMap;
import static ch.post.it.evoting.verifier.backend.tools.TranslationHelper.getFromResourceBundle;

import java.nio.file.Path;
import java.util.stream.Stream;

import org.springframework.stereotype.Component;

import com.google.common.collect.MoreCollectors;

import ch.ech.xmlns.ech_0222._3.Delivery;
import ch.post.it.evoting.cryptoprimitives.collection.ImmutableMap;
import ch.post.it.evoting.evotinglibraries.domain.configuration.SetupComponentTallyDataPayload;
import ch.post.it.evoting.evotinglibraries.domain.mixnet.ControlComponentShufflePayload;
import ch.post.it.evoting.evotinglibraries.domain.mixnet.ElectionEventContextPayload;
import ch.post.it.evoting.evotinglibraries.domain.mixnet.SetupComponentPublicKeysPayload;
import ch.post.it.evoting.evotinglibraries.domain.mixnet.TallyComponentShufflePayload;
import ch.post.it.evoting.evotinglibraries.domain.tally.TallyComponentVotesPayload;
import ch.post.it.evoting.evotinglibraries.xml.xmlns.evotingconfig.AuthorizationType;
import ch.post.it.evoting.evotinglibraries.xml.xmlns.evotingconfig.Configuration;
import ch.post.it.evoting.verifier.backend.AbstractVerification;
import ch.post.it.evoting.verifier.backend.Category;
import ch.post.it.evoting.verifier.backend.VerificationDefinition;
import ch.post.it.evoting.verifier.backend.VerificationResult;
import ch.post.it.evoting.verifier.backend.event.TallyEvent;
import ch.post.it.evoting.verifier.backend.processor.ResultPublisherService;
import ch.post.it.evoting.verifier.backend.tools.ElectionDataExtractionService;
import ch.post.it.evoting.verifier.backend.verifications.tally.TallyVerificationSuite;

@Component
public class VerifyTallyControlComponent extends AbstractVerification {

	private final ElectionDataExtractionService extractionService;
	private final VerifyTallyControlComponentAlgorithm verifyTallyControlComponentAlgorithm;

	protected VerifyTallyControlComponent(final ElectionDataExtractionService extractionService,
			final VerifyTallyControlComponentAlgorithm verifyTallyControlComponentAlgorithm,
			final ResultPublisherService resultPublisherService) {
		super(resultPublisherService);
		this.extractionService = extractionService;
		this.verifyTallyControlComponentAlgorithm = verifyTallyControlComponentAlgorithm;
	}

	@Override
	public VerificationDefinition getVerificationDefinition() {
		final VerificationDefinition definition = new VerificationDefinition();
		definition.setBlock(TallyVerificationSuite.BLOCK_NAME);
		definition.setCategory(Category.EVIDENCE);
		definition.setDescription(getFromResourceBundle(TallyVerificationSuite.RESOURCE_BUNDLE_NAME, "tally.verification1002.description"));
		definition.setId("10.02");
		definition.setName("VerifyTallyControlComponent");
		definition.addVerifierEvent(TallyEvent.TYPE);
		return definition;
	}

	@Override
	@SuppressWarnings("java:S117")
	public VerificationResult verify(final Path inputDirectoryPath) {
		final ElectionEventContextPayload electionEventContextPayload = extractionService.getElectionEventContextPayload(inputDirectoryPath);
		final SetupComponentPublicKeysPayload setupComponentPublicKeysPayload = extractionService.getSetupComponentPublicKeysPayload(
				inputDirectoryPath);
		final VerifyTallyControlComponentContext context = new VerifyTallyControlComponentContext(electionEventContextPayload,
				setupComponentPublicKeysPayload);

		final Stream<ControlComponentShufflePayload> lastControlComponentShufflePayloads = extractionService.getLastControlComponentShufflePayloads(
				inputDirectoryPath);
		final Stream<TallyComponentShufflePayload> tallyComponentShufflePayloads = extractionService.getTallyComponentShufflePayloads(
				inputDirectoryPath);
		final Configuration electionEventConfiguration = extractionService.getCantonConfig(inputDirectoryPath);
		final Delivery tallyControlComponentDetailedResults = extractionService.getTallyComponentEch0222(inputDirectoryPath);
		final ImmutableMap<AuthorizationType, TallyComponentVotesPayload> tallyControlComponentVotesPerAuthorization = getAuthorizationNameToTallyComponentVotesPayloadMap(
				inputDirectoryPath, electionEventContextPayload, electionEventConfiguration);
		final VerifyTallyControlComponentInput input = new VerifyTallyControlComponentInput(lastControlComponentShufflePayloads,
				tallyComponentShufflePayloads, electionEventConfiguration, tallyControlComponentDetailedResults,
				tallyControlComponentVotesPerAuthorization
		);

		final boolean result = verifyTallyControlComponentAlgorithm.verifyTallyControlComponent(context, input);
		if (result) {
			return VerificationResult.success(getVerificationDefinition());
		} else {
			return VerificationResult.failure(getVerificationDefinition(),
					getFromResourceBundle(TallyVerificationSuite.RESOURCE_BUNDLE_NAME, "tally.verification1002.nok.message"));
		}
	}

	/**
	 * Extract the {@link SetupComponentTallyDataPayload} and {@link TallyComponentVotesPayload} to create a mapping between the ballot box default
	 * title and the {@link TallyComponentVotesPayload}.
	 */
	private ImmutableMap<AuthorizationType, TallyComponentVotesPayload> getAuthorizationNameToTallyComponentVotesPayloadMap(final Path inputDirectoryPath,
			final ElectionEventContextPayload electionEventContextPayload, final Configuration electionEventConfiguration) {

		record TallyComponentVotesTuple(AuthorizationType authorization, TallyComponentVotesPayload payload) {
		}

		return electionEventContextPayload.getElectionEventContext().verificationCardSetContexts().stream()
				.map(verificationCardSetContext -> {
					final String ballotBoxId = verificationCardSetContext.getBallotBoxId();
					final String verificationCardSetId = verificationCardSetContext.getVerificationCardSetId();

					final SetupComponentTallyDataPayload setupComponentTallyDataPayload = extractionService.getSetupComponentTallyDataPayload(
							inputDirectoryPath, verificationCardSetId);
					final String ballotBoxDefaultTitle = setupComponentTallyDataPayload.getBallotBoxDefaultTitle();

					final AuthorizationType authorization = electionEventConfiguration.getAuthorizations()
							.getAuthorization().stream()
							.filter(authorizationType -> authorizationType.getAuthorizationName().equals(ballotBoxDefaultTitle))
							.collect(MoreCollectors.onlyElement());

					final TallyComponentVotesPayload tallyComponentVotesPayload = extractionService.getTallyComponentVotesPayload(
							inputDirectoryPath, ballotBoxId);

					return new TallyComponentVotesTuple(authorization, tallyComponentVotesPayload);
				})
				.collect(toImmutableMap(TallyComponentVotesTuple::authorization, TallyComponentVotesTuple::payload));
	}
}
