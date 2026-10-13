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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrowsExactly;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.spy;

import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Stream;

import javax.xml.datatype.DatatypeFactory;
import javax.xml.datatype.Duration;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import ch.post.it.evoting.cryptoprimitives.collection.ImmutableList;
import ch.post.it.evoting.evotinglibraries.domain.election.ElectionEventContext;
import ch.post.it.evoting.evotinglibraries.domain.election.VerificationCardSetContext;
import ch.post.it.evoting.evotinglibraries.xml.xmlns.evotingconfig.AuthorizationObjectType;
import ch.post.it.evoting.evotinglibraries.xml.xmlns.evotingconfig.AuthorizationType;
import ch.post.it.evoting.evotinglibraries.xml.xmlns.evotingconfig.Configuration;
import ch.post.it.evoting.evotinglibraries.xml.xmlns.evotingconfig.DomainOfInfluenceType;
import ch.post.it.evoting.verifier.backend.VerificationResult;
import ch.post.it.evoting.verifier.backend.tools.ElectionDataExtractionService;
import ch.post.it.evoting.verifier.backend.tools.TranslationHelper;
import ch.post.it.evoting.verifier.protocol.setup.SetupVerificationSuite;
import ch.post.it.evoting.verifier.protocol.setup.SetupVerificationTest;

@DisplayName("VerifyAuthorizationVerificationCardSetConsistencyService")
class VerifyAuthorizationVerificationCardSetConsistencyServiceTest extends SetupVerificationTest {

	private static final String OTHER_DOMAIN_OF_INFLUENCE_IDENTIFICATION = "doid-other";
	private static final Duration ONE_MINUTE = DatatypeFactory.newDefaultInstance().newDuration("PT1M");

	@BeforeAll
	static void setupAll() {
		verification = new VerifyAuthorizationVerificationCardSetConsistencyService(resultPublisherServiceMock, electionDataExtractionService);
	}

	@Test
	@DisplayName("valid dataset is successful")
	void verifyOk() {
		final VerificationResult verificationResult = verification.verify(datasetPath);

		final VerificationResult expectedResult = VerificationResult.success(verification.getVerificationDefinition());
		assertEquals(expectedResult, verificationResult);
	}

	@Test
	@DisplayName("verification card set alias without the vcs_ prefix throws IllegalArgumentException")
	void verifyNokVerificationCardSetAliasNoPrefix() {
		final ElectionEventContext electionEventContext = electionDataExtractionService.getElectionEventContext(datasetPath);
		final ImmutableList<VerificationCardSetContext> verificationCardSetContexts = electionEventContext.verificationCardSetContexts();
		final VerificationCardSetContext verificationCardSetContext = verificationCardSetContexts.get(0);

		final String wrongAlias = verificationCardSetContext.getVerificationCardSetAlias().replaceFirst("vcs_", "");

		final VerificationCardSetContext verificationCardSetContextWrongAlias = new VerificationCardSetContext.Builder()
				.setVerificationCardSetId(verificationCardSetContext.getVerificationCardSetId())
				.setVerificationCardSetAlias(wrongAlias)
				.setVerificationCardSetDescription(verificationCardSetContext.getVerificationCardSetDescription())
				.setBallotBoxId(verificationCardSetContext.getBallotBoxId())
				.setBallotBoxStartTime(verificationCardSetContext.getBallotBoxStartTime())
				.setBallotBoxFinishTime(verificationCardSetContext.getBallotBoxFinishTime())
				.setGracePeriod(verificationCardSetContext.getGracePeriod())
				.setPrimesMappingTable(verificationCardSetContext.getPrimesMappingTable())
				.setElectoralModelContext(verificationCardSetContext.getElectoralModelContext())
				.setNumberOfEligibleVoters(verificationCardSetContext.getNumberOfEligibleVoters())
				.setTestBallotBox(verificationCardSetContext.isTestBallotBox())
				.build();
		final ImmutableList<VerificationCardSetContext> verificationCardSetContextsModified = ImmutableList.of(verificationCardSetContextWrongAlias)
				.append(verificationCardSetContexts.subList(1, verificationCardSetContexts.size()));

		final ElectionEventContext electionEventContextModified = new ElectionEventContext(
				electionEventContext.electionEventId(),
				electionEventContext.electionEventAlias(),
				electionEventContext.electionEventDescription(),
				verificationCardSetContextsModified,
				electionEventContext.startTime(),
				electionEventContext.finishTime(),
				electionEventContext.maximumNumberOfVotingOptions(),
				electionEventContext.maximumNumberOfSelections(),
				electionEventContext.maximumNumberOfWriteInsPlusOne(),
				electionEventContext.presentationGroups()
		);

		final ElectionDataExtractionService extractionServiceSpy = spy(electionDataExtractionService);
		doReturn(electionEventContextModified).when(extractionServiceSpy).getElectionEventContext(datasetPath);

		final VerifyAuthorizationVerificationCardSetConsistencyService verificationNoPrefix = new VerifyAuthorizationVerificationCardSetConsistencyService(
				resultPublisherServiceMock, extractionServiceSpy);

		final IllegalArgumentException exception = assertThrowsExactly(IllegalArgumentException.class,
				() -> verificationNoPrefix.verify(datasetPath));
		assertEquals("All verification card set aliases must start with the prefix 'vcs_'.", exception.getMessage());
	}

	@Test
	@DisplayName("voter referencing an unknown authorization throws IllegalArgumentException")
	void verifyNokVoterUnknownAuthorization() {
		final Configuration configuration = electionDataExtractionService.getCantonConfig(datasetPath);
		configuration.getRegister().getVoter().getFirst().setAuthorization("unknown-authorization");

		final VerifyAuthorizationVerificationCardSetConsistencyService verificationUnknownAuthorization = verificationWithConfiguration(
				configuration);

		final IllegalArgumentException exception = assertThrowsExactly(IllegalArgumentException.class,
				() -> verificationUnknownAuthorization.verify(datasetPath));
		assertEquals("Every voter's authorization must reference an existing authorizationIdentification in the configuration XML.",
				exception.getMessage());
	}

	@Test
	@DisplayName("authorization without voters throws IllegalArgumentException")
	void verifyNokAuthorizationWithoutVoters() {
		final Configuration configuration = electionDataExtractionService.getCantonConfig(datasetPath);
		configuration.getAuthorizations().getAuthorization()
				.add(new AuthorizationType().withAuthorizationIdentification("authorization-without-voters"));

		final VerifyAuthorizationVerificationCardSetConsistencyService verificationNoVoters = verificationWithConfiguration(configuration);

		final IllegalArgumentException exception = assertThrowsExactly(IllegalArgumentException.class,
				() -> verificationNoVoters.verify(datasetPath));
		assertEquals("Every authorization a in a_vector must have N_A >= 1.", exception.getMessage());
	}

	@Test
	@DisplayName("voter total different from the number of voters throws IllegalStateException")
	void verifyNokBadVoterTotal() {
		final Configuration configuration = electionDataExtractionService.getCantonConfig(datasetPath);
		final int numberOfVoters = configuration.getRegister().getVoter().size();
		final int voterTotal = numberOfVoters - 1;
		configuration.getHeader().setVoterTotal(voterTotal);

		final VerifyAuthorizationVerificationCardSetConsistencyService verificationBadVoterTotal = verificationWithConfiguration(configuration);

		final IllegalStateException exception = assertThrowsExactly(IllegalStateException.class,
				() -> verificationBadVoterTotal.verify(datasetPath));
		assertEquals("voterTotal must be equal to the number of voters in the configuration XML. [voterTotal: %s, numberOfVoters: %s]"
				.formatted(voterTotal, numberOfVoters), exception.getMessage());
	}

	@Test
	@DisplayName("voters moved between authorizations with unchanged total fails")
	void verifyNokVotersMovedBetweenAuthorizations() {
		final Configuration configuration = electionDataExtractionService.getCantonConfig(datasetPath);
		final String from = configuration.getAuthorizations().getAuthorization().getLast().getAuthorizationIdentification();
		final String to = configuration.getAuthorizations().getAuthorization().getFirst().getAuthorizationIdentification();

		configuration.getRegister().getVoter().stream()
				.filter(voter -> voter.getAuthorization().equals(from))
				.findFirst()
				.orElseThrow()
				.setAuthorization(to);

		final VerificationResult verificationResult = verificationWithConfiguration(configuration).verify(datasetPath);

		final VerificationResult expectedFailure = VerificationResult.failure(verification.getVerificationDefinition(),
				TranslationHelper.getFromResourceBundle(SetupVerificationSuite.RESOURCE_BUNDLE_NAME, "setup.verification314.nok.message"));
		assertEquals(expectedFailure, verificationResult);
	}

	@Test
	@DisplayName("domains of influence of an authorization in a different order is successful")
	void verifyOkDifferentOrderDoI() {
		final Configuration configuration = electionDataExtractionService.getCantonConfig(datasetPath);
		final List<AuthorizationObjectType> authorizationObject = configuration.getAuthorizations().getAuthorization().get(1)
				.getAuthorizationObject();
		final DomainOfInfluenceType domainOfInfluence = authorizationObject.getFirst().getDomainOfInfluence();
		authorizationObject.getFirst().withDomainOfInfluence(authorizationObject.getLast().getDomainOfInfluence());
		authorizationObject.getLast().withDomainOfInfluence(domainOfInfluence);

		final VerificationResult verificationResult = verificationWithConfiguration(configuration).verify(datasetPath);

		final VerificationResult expectedResult = VerificationResult.success(verification.getVerificationDefinition());
		assertEquals(expectedResult, verificationResult);
	}

	@Test
	@DisplayName("an authorization object pointing to an already present domain of influence is successful")
	void verifyOkDuplicateDoI() {
		final Configuration configuration = electionDataExtractionService.getCantonConfig(datasetPath);
		final List<AuthorizationObjectType> authorizationObject = configuration.getAuthorizations()
				.getAuthorization()
				.get(1)
				.getAuthorizationObject();
		final String existingDomainOfInfluenceIdentification = authorizationObject.getFirst()
				.getDomainOfInfluence()
				.getDomainOfInfluenceIdentification();
		authorizationObject.add(new AuthorizationObjectType()
				.withDomainOfInfluence(new DomainOfInfluenceType().withDomainOfInfluenceIdentification(existingDomainOfInfluenceIdentification))
		);

		final VerificationResult verificationResult = verificationWithConfiguration(configuration).verify(datasetPath);

		final VerificationResult expectedResult = VerificationResult.success(verification.getVerificationDefinition());
		assertEquals(expectedResult, verificationResult);
	}

	@Test
	@DisplayName("replaced domain of influence of an authorization fails")
	void verifyNokReplacedDoI() {
		final Configuration configuration = electionDataExtractionService.getCantonConfig(datasetPath);
		configuration.getAuthorizations()
				.getAuthorization()
				.getFirst()
				.getAuthorizationObject()
				.getFirst()
				.getDomainOfInfluence()
				.setDomainOfInfluenceIdentification(OTHER_DOMAIN_OF_INFLUENCE_IDENTIFICATION);

		final VerificationResult verificationResult = verificationWithConfiguration(configuration).verify(datasetPath);

		final VerificationResult expectedFailure = VerificationResult.failure(verification.getVerificationDefinition(),
				TranslationHelper.getFromResourceBundle(SetupVerificationSuite.RESOURCE_BUNDLE_NAME, "setup.verification314.nok.message"));
		assertEquals(expectedFailure, verificationResult);
	}

	@Test
	@DisplayName("additional domain of influence of an authorization fails")
	void verifyNokAdditionalDoI() {
		final Configuration configuration = electionDataExtractionService.getCantonConfig(datasetPath);
		configuration.getAuthorizations()
				.getAuthorization()
				.getFirst()
				.getAuthorizationObject()
				.add(new AuthorizationObjectType()
						.withDomainOfInfluence(
								new DomainOfInfluenceType().withDomainOfInfluenceIdentification(OTHER_DOMAIN_OF_INFLUENCE_IDENTIFICATION)
						)
				);

		final VerificationResult verificationResult = verificationWithConfiguration(configuration).verify(datasetPath);

		final VerificationResult expectedFailure = VerificationResult.failure(verification.getVerificationDefinition(),
				TranslationHelper.getFromResourceBundle(SetupVerificationSuite.RESOURCE_BUNDLE_NAME, "setup.verification314.nok.message"));
		assertEquals(expectedFailure, verificationResult);
	}

	@Test
	@DisplayName("missing domain of influence of an authorization fails")
	void verifyNokMissingDoI() {
		final Configuration configuration = electionDataExtractionService.getCantonConfig(datasetPath);
		configuration.getAuthorizations().getAuthorization().get(1).getAuthorizationObject().removeLast();

		final VerificationResult verificationResult = verificationWithConfiguration(configuration).verify(datasetPath);

		final VerificationResult expectedFailure = VerificationResult.failure(verification.getVerificationDefinition(),
				TranslationHelper.getFromResourceBundle(SetupVerificationSuite.RESOURCE_BUNDLE_NAME, "setup.verification314.nok.message"));
		assertEquals(expectedFailure, verificationResult);
	}

	@ParameterizedTest(name = "modified authorization {0} fails")
	@MethodSource("authorizationFieldModifications")
	void verifyNokModifiedAuthorizationField(final String field, final Consumer<AuthorizationType> modification) {
		final Configuration configuration = electionDataExtractionService.getCantonConfig(datasetPath);
		modification.accept(configuration.getAuthorizations().getAuthorization().getFirst());

		final VerificationResult verificationResult = verificationWithConfiguration(configuration).verify(datasetPath);

		final VerificationResult expectedFailure = VerificationResult.failure(verification.getVerificationDefinition(),
				TranslationHelper.getFromResourceBundle(SetupVerificationSuite.RESOURCE_BUNDLE_NAME, "setup.verification314.nok.message"));
		assertEquals(expectedFailure, verificationResult);
	}

	private static Stream<Arguments> authorizationFieldModifications() {
		return Stream.of(
				Arguments.of("name", (Consumer<AuthorizationType>) a -> a.setAuthorizationName(a.getAuthorizationName() + "-other")),
				Arguments.of("test flag", (Consumer<AuthorizationType>) a -> a.setAuthorizationTest(!a.isAuthorizationTest())),
				Arguments.of("from date", (Consumer<AuthorizationType>) a -> a.getAuthorizationFromDate().add(ONE_MINUTE)),
				Arguments.of("to date", (Consumer<AuthorizationType>) a -> a.getAuthorizationToDate().add(ONE_MINUTE)),
				Arguments.of("grace period", (Consumer<AuthorizationType>) a -> a.setAuthorizationGracePeriod(a.getAuthorizationGracePeriod() + 1))
		);
	}

	private static VerifyAuthorizationVerificationCardSetConsistencyService verificationWithConfiguration(final Configuration configuration) {
		final ElectionDataExtractionService extractionServiceSpy = spy(electionDataExtractionService);
		doReturn(configuration).when(extractionServiceSpy).getCantonConfig(datasetPath);
		return new VerifyAuthorizationVerificationCardSetConsistencyService(resultPublisherServiceMock, extractionServiceSpy);
	}
}
