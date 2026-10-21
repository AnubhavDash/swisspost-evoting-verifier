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

import static ch.post.it.evoting.cryptoprimitives.collection.ImmutableList.toImmutableList;
import static ch.post.it.evoting.cryptoprimitives.collection.ImmutableMap.toImmutableMap;
import static ch.post.it.evoting.cryptoprimitives.collection.ImmutableSet.toImmutableSet;
import static com.google.common.base.Preconditions.checkArgument;
import static com.google.common.base.Preconditions.checkNotNull;
import static com.google.common.base.Preconditions.checkState;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

import ch.post.it.evoting.cryptoprimitives.collection.ImmutableList;
import ch.post.it.evoting.cryptoprimitives.collection.ImmutableMap;
import ch.post.it.evoting.cryptoprimitives.collection.ImmutableSet;
import ch.post.it.evoting.evotinglibraries.domain.LocalDateTimeUtils;
import ch.post.it.evoting.evotinglibraries.domain.election.ElectionEventContext;
import ch.post.it.evoting.evotinglibraries.domain.election.ElectoralModelContext;
import ch.post.it.evoting.evotinglibraries.domain.election.ElectoralModelContextFactory;
import ch.post.it.evoting.evotinglibraries.domain.electoralmodel.PresentationGroup;
import ch.post.it.evoting.evotinglibraries.xml.mapper.PresentationGroupsMapper;
import ch.post.it.evoting.evotinglibraries.xml.xmlns.evotingconfig.AuthorizationObjectType;
import ch.post.it.evoting.evotinglibraries.xml.xmlns.evotingconfig.AuthorizationType;
import ch.post.it.evoting.evotinglibraries.xml.xmlns.evotingconfig.Configuration;
import ch.post.it.evoting.evotinglibraries.xml.xmlns.evotingconfig.DomainOfInfluenceType;
import ch.post.it.evoting.evotinglibraries.xml.xmlns.evotingconfig.PresentationGroupsType;
import ch.post.it.evoting.evotinglibraries.xml.xmlns.evotingconfig.VoterType;
import ch.post.it.evoting.verifier.backend.AbstractVerificationService;
import ch.post.it.evoting.verifier.backend.Category;
import ch.post.it.evoting.verifier.backend.VerificationDefinition;
import ch.post.it.evoting.verifier.backend.VerificationResult;
import ch.post.it.evoting.verifier.backend.event.SetupEvent;
import ch.post.it.evoting.verifier.backend.processor.ResultPublisherService;
import ch.post.it.evoting.verifier.backend.tools.ElectionDataExtractionService;
import ch.post.it.evoting.verifier.backend.tools.TranslationHelper;
import ch.post.it.evoting.verifier.protocol.setup.SetupVerificationSuite;

@Service
public class VerifyAuthorizationVerificationCardSetConsistencyService extends AbstractVerificationService {

	private static final String VERIFICATION_CARD_SET_PREFIX = "vcs_";

	private final ElectionDataExtractionService extractionService;

	protected VerifyAuthorizationVerificationCardSetConsistencyService(
			final ResultPublisherService resultPublisherService,
			final ElectionDataExtractionService extractionService) {
		super(resultPublisherService);
		this.extractionService = extractionService;
	}

	@Override
	public VerificationDefinition getVerificationDefinition() {
		final VerificationDefinition definition = new VerificationDefinition();
		definition.setBlock(SetupVerificationSuite.BLOCK_NAME);
		definition.setCategory(Category.CONSISTENCY);
		definition.setDescription(
				TranslationHelper.getFromResourceBundle(SetupVerificationSuite.RESOURCE_BUNDLE_NAME, "setup.verification314.description"));
		definition.setId("03.14");
		definition.setName("VerifyAuthorizationVerificationCardSetConsistency");
		definition.addVerifierEvent(SetupEvent.TYPE);
		return definition;
	}

	@Override
	public VerificationResult verify(final Path inputDirectoryPath) {
		final Configuration electionEventConfiguration = extractionService.getCantonConfig(inputDirectoryPath);
		final ElectionEventContext electionEventContext = extractionService.getElectionEventContext(inputDirectoryPath);

		final boolean result = verifyAuthorizationVerificationCardSetConsistency(electionEventConfiguration, electionEventContext);

		if (result) {
			return VerificationResult.success(getVerificationDefinition());
		} else {
			return VerificationResult.failure(getVerificationDefinition(),
					TranslationHelper.getFromResourceBundle(SetupVerificationSuite.RESOURCE_BUNDLE_NAME, "setup.verification314.nok.message"));
		}
	}

	@SuppressWarnings("java:S117")
	private boolean verifyAuthorizationVerificationCardSetConsistency(final Configuration electionEventConfiguration,
			final ElectionEventContext electionEventContext) {

		checkNotNull(electionEventConfiguration);
		checkNotNull(electionEventContext);

		// Require.
		final Set<String> authorizationIdentifications = electionEventConfiguration.getAuthorizations().getAuthorization().stream()
				.map(AuthorizationType::getAuthorizationIdentification)
				.collect(Collectors.toSet());
		checkArgument(electionEventConfiguration.getRegister().getVoter().stream()
						.map(VoterType::getAuthorization)
						.allMatch(authorizationIdentifications::contains),
				"Every voter's authorization must reference an existing authorizationIdentification in the configuration XML.");

		final Set<String> votersAuthorizationIdentifications = electionEventConfiguration.getRegister().getVoter().stream()
				.map(VoterType::getAuthorization)
				.collect(Collectors.toSet());
		checkArgument(electionEventConfiguration.getAuthorizations().getAuthorization().stream()
						.map(AuthorizationType::getAuthorizationIdentification)
						.allMatch(votersAuthorizationIdentifications::contains),
				"Every authorization a in a_vector must have N_A >= 1."
		);

		final int voterTotal = electionEventConfiguration.getHeader().getVoterTotal();
		final int numberOfVoters = electionEventConfiguration.getRegister().getVoter().size();
		checkState(voterTotal == numberOfVoters,
				"voterTotal must be equal to the number of voters in the configuration XML. [voterTotal: %s, numberOfVoters: %s]", voterTotal,
				numberOfVoters);

		// Operation.
		// 1.
		final ImmutableMap<String, Long> N = ImmutableMap.from(electionEventConfiguration.getRegister().getVoter().stream()
				.collect(Collectors.groupingBy(VoterType::getAuthorization, Collectors.counting())));

		// 2.
		final PresentationGroupsType presentationGroupsType = electionEventConfiguration.getContest().getPresentationGroups();
		final ImmutableList<PresentationGroup> presentationGroups = presentationGroupsType.getPresentationGroup().stream()
				.map(presentationGroupType ->
						PresentationGroupsMapper.INSTANCE.presentationGroupTypeToPresentationGroup(electionEventConfiguration, presentationGroupType))
				.collect(toImmutableList());

		final ImmutableMap<String, ElectoralModelContext> Lambda = electionEventConfiguration.getAuthorizations()
				.getAuthorization().stream()
				.collect(toImmutableMap(
						AuthorizationType::getAuthorizationIdentification,
						a -> {
							final ImmutableList<String> dois = a.getAuthorizationObject().stream()
									.map(AuthorizationObjectType::getDomainOfInfluence)
									.map(DomainOfInfluenceType::getDomainOfInfluenceIdentification)
									.collect(toImmutableList());

							return ElectoralModelContextFactory.create(presentationGroups, dois);
						}
				));

		// 3.
		final ImmutableSet<Tuple> A = electionEventConfiguration.getAuthorizations().getAuthorization().stream()
				.map(a -> new Tuple(
						a.getAuthorizationIdentification(),
						a.getAuthorizationName(),
						a.isAuthorizationTest(),
						LocalDateTimeUtils.fromXMLGregorianCalendar(a.getAuthorizationFromDate()),
						LocalDateTimeUtils.fromXMLGregorianCalendar(a.getAuthorizationToDate()),
						a.getAuthorizationGracePeriod(),
						Lambda.get(a.getAuthorizationIdentification()), // Lambda_a
						N.get(a.getAuthorizationIdentification()) // N_a
				))
				.collect(toImmutableSet());

		// 4.
		final ImmutableSet<Tuple> V = electionEventContext.verificationCardSetContexts().stream()
				.map(vcs -> new Tuple(
						vcs.getVerificationCardSetAlias().replaceFirst(VERIFICATION_CARD_SET_PREFIX, ""), // vcsAlias with vcs_ stripped
						vcs.getVerificationCardSetDescription(), // vcsDesc
						vcs.isTestBallotBox(),
						vcs.getBallotBoxStartTime(), // t_s_bb
						vcs.getBallotBoxFinishTime(), // t_f_bb
						vcs.getGracePeriod(),
						vcs.getElectoralModelContext(), // Lambda_vcs
						vcs.getNumberOfEligibleVoters() // N_E
				))
				.collect(toImmutableSet());

		// 5.
		return A.equals(V);
	}

	private record Tuple(String authorizationIdentification, String authorizationName, boolean authorizationTest, LocalDateTime authorizationFromDate,
						 LocalDateTime authorizationToDate, int authorizationGracePeriod, ElectoralModelContext electoralModelContext,
						 long numberOfVoters) {
	}
}
