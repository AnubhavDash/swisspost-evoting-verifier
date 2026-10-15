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
package ch.post.it.evoting.verifier.protocol.tally.consistency;

import static ch.post.it.evoting.cryptoprimitives.collection.ImmutableList.toImmutableList;
import static ch.post.it.evoting.verifier.backend.tools.TranslationHelper.getFromResourceBundle;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.spy;

import java.util.Comparator;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.google.common.collect.Streams;

import ch.post.it.evoting.cryptoprimitives.collection.ImmutableList;
import ch.post.it.evoting.evotinglibraries.domain.common.EncryptedVerifiableVote;
import ch.post.it.evoting.evotinglibraries.domain.tally.ControlComponentBallotBoxPayload;
import ch.post.it.evoting.verifier.backend.VerificationResult;
import ch.post.it.evoting.verifier.backend.tools.ElectionDataExtractionService;
import ch.post.it.evoting.verifier.protocol.tally.TallyVerificationSuite;
import ch.post.it.evoting.verifier.protocol.tally.TallyVerificationTest;

@DisplayName("VerifyConfirmedEncryptedVotesConsistencyService with")
class VerifyConfirmedEncryptedVotesConsistencyServiceTest extends TallyVerificationTest {

	@BeforeAll
	static void setupAll() {
		verification = new VerifyConfirmedEncryptedVotesConsistencyService(resultPublisherServiceMock, electionDataExtractionService);
	}

	@Test
	@DisplayName("valid input files is successful")
	void testVerifyOk() {
		final VerificationResult verificationResult = verification.verify(datasetPath);

		final VerificationResult expectedResult = VerificationResult.success(verification.getVerificationDefinition());
		assertEquals(expectedResult, verificationResult);
	}

	@Test
	@DisplayName("confirmed encrypted vote missing in one control component ballot box fails")
	void testVerifyNok() {
		final Stream<ControlComponentBallotBoxPayload> controlComponentBallotBoxPayloads = electionDataExtractionService.getAllControlComponentBallotBoxPayloadsOrderedByNodeId(
				datasetPath);
		final ControlComponentBallotBoxPayload payloadWithVotes = controlComponentBallotBoxPayloads
				.filter(payload -> payload.getConfirmedEncryptedVotes().size() > 1 && payload.getNodeId() == 1)
				.findFirst().orElseThrow(() -> new IllegalStateException("Could not find a ballot box payload with enough votes"));
		final ImmutableList<EncryptedVerifiableVote> confirmedEncryptedVotes = payloadWithVotes.getConfirmedEncryptedVotes();
		final ImmutableList<EncryptedVerifiableVote> confirmedEncryptedVotesWithMissingVote = confirmedEncryptedVotes.stream().skip(1)
				.collect(toImmutableList());
		final ControlComponentBallotBoxPayload newPayload = new ControlComponentBallotBoxPayload(
				payloadWithVotes.getEncryptionGroup(), payloadWithVotes.getElectionEventId(), payloadWithVotes.getBallotBoxId(),
				payloadWithVotes.getNodeId(),
				confirmedEncryptedVotesWithMissingVote);
		final ImmutableList<ControlComponentBallotBoxPayload> newControlComponentBallotBoxPayloads = Streams.concat(Stream.of(newPayload),
				electionDataExtractionService.getControlComponentBallotBoxPayloadsOrderedByNodeId(datasetPath, newPayload.getBallotBoxId())
						.filter(payload -> payload.getNodeId() != 1)).collect(toImmutableList());

		final ElectionDataExtractionService extractionServiceSpy = spy(electionDataExtractionService);
		doAnswer(invocationOnMock -> newControlComponentBallotBoxPayloads.stream()).when(extractionServiceSpy)
				.getControlComponentBallotBoxPayloadsOrderedByNodeId(datasetPath, newPayload.getBallotBoxId());
		final VerifyConfirmedEncryptedVotesConsistencyService verificationWithMock = new VerifyConfirmedEncryptedVotesConsistencyService(
				resultPublisherServiceMock, extractionServiceSpy);

		final VerificationResult verificationResult = verificationWithMock.verify(datasetPath);

		final VerificationResult expectedResult = VerificationResult.failure(verificationWithMock.getVerificationDefinition(), getFromResourceBundle(
				TallyVerificationSuite.RESOURCE_BUNDLE_NAME, "tally.verification808.nok.message"));
		assertEquals(expectedResult, verificationResult);
	}

	@Test
	@DisplayName("confirmed encrypted votes in a different order is successful")
	void testVerifyOkWithDifferentOrder() {
		final Stream<ControlComponentBallotBoxPayload> controlComponentBallotBoxPayloads = electionDataExtractionService.getAllControlComponentBallotBoxPayloadsOrderedByNodeId(
				datasetPath);
		final ControlComponentBallotBoxPayload payloadWithVotes = controlComponentBallotBoxPayloads
				.filter(payload -> payload.getConfirmedEncryptedVotes().size() > 1 && payload.getNodeId() == 1)
				.findFirst().orElseThrow(() -> new IllegalStateException("Could not find a ballot box payload with enough votes"));
		final ImmutableList<EncryptedVerifiableVote> confirmedEncryptedVotes = payloadWithVotes.getConfirmedEncryptedVotes();
		final ImmutableList<EncryptedVerifiableVote> reversedVotes = confirmedEncryptedVotes.stream()
				.sorted(Comparator.comparing(vote -> vote.contextIds().verificationCardId(), Comparator.reverseOrder()))
				.collect(toImmutableList());
		final ControlComponentBallotBoxPayload spiedPayload = spy(payloadWithVotes);
		doAnswer(invocationOnMock -> reversedVotes).when(spiedPayload).getConfirmedEncryptedVotes();
		final ImmutableList<ControlComponentBallotBoxPayload> newControlComponentBallotBoxPayloads = Streams.concat(Stream.of(spiedPayload),
				electionDataExtractionService.getControlComponentBallotBoxPayloadsOrderedByNodeId(datasetPath, payloadWithVotes.getBallotBoxId())
						.filter(payload -> payload.getNodeId() != 1)).collect(toImmutableList());

		final ElectionDataExtractionService extractionServiceSpy = spy(electionDataExtractionService);
		doAnswer(invocationOnMock -> newControlComponentBallotBoxPayloads.stream()).when(extractionServiceSpy)
				.getControlComponentBallotBoxPayloadsOrderedByNodeId(datasetPath, payloadWithVotes.getBallotBoxId());
		final VerifyConfirmedEncryptedVotesConsistencyService verificationWithMock = new VerifyConfirmedEncryptedVotesConsistencyService(
				resultPublisherServiceMock, extractionServiceSpy);

		final VerificationResult verificationResult = verificationWithMock.verify(datasetPath);

		final VerificationResult expectedResult = VerificationResult.success(verificationWithMock.getVerificationDefinition());
		assertEquals(expectedResult, verificationResult);
	}
}