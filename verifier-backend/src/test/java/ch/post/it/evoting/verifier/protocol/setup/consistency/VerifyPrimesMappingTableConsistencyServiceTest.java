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
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.spy;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.google.common.collect.MoreCollectors;

import ch.post.it.evoting.cryptoprimitives.collection.ImmutableList;
import ch.post.it.evoting.cryptoprimitives.collection.ImmutableMap;
import ch.post.it.evoting.cryptoprimitives.math.GqGroup;
import ch.post.it.evoting.cryptoprimitives.math.GroupVector;
import ch.post.it.evoting.cryptoprimitives.math.PrimeGqElement;
import ch.post.it.evoting.evotinglibraries.domain.election.ActualVotingOption;
import ch.post.it.evoting.evotinglibraries.domain.election.ElectionEventContext;
import ch.post.it.evoting.evotinglibraries.domain.election.PartialPrimesMappingTableEntry;
import ch.post.it.evoting.evotinglibraries.domain.election.PrimesMappingTable;
import ch.post.it.evoting.evotinglibraries.domain.election.PrimesMappingTableEntry;
import ch.post.it.evoting.evotinglibraries.domain.election.VerificationCardSetContext;
import ch.post.it.evoting.evotinglibraries.domain.mixnet.ElectionEventContextPayload;
import ch.post.it.evoting.evotinglibraries.xml.primesmappingtable.PartialPrimesMappingTableEntryBuilder;
import ch.post.it.evoting.evotinglibraries.xml.xmlns.evotingconfig.AbstentionPositionType;
import ch.post.it.evoting.evotinglibraries.xml.xmlns.evotingconfig.AbstentionPositionsType;
import ch.post.it.evoting.evotinglibraries.xml.xmlns.evotingconfig.Configuration;
import ch.post.it.evoting.evotinglibraries.xml.xmlns.evotingconfig.ElectionGroupType;
import ch.post.it.evoting.evotinglibraries.xml.xmlns.evotingconfig.PresentationGroupElectionGroupType;
import ch.post.it.evoting.evotinglibraries.xml.xmlns.evotingconfig.PresentationGroupElectionsType;
import ch.post.it.evoting.evotinglibraries.xml.xmlns.evotingconfig.VoteInformationType;
import ch.post.it.evoting.evotinglibraries.xml.xmlns.evotingconfig.VoteType;
import ch.post.it.evoting.verifier.backend.VerificationResult;
import ch.post.it.evoting.verifier.backend.tools.ElectionDataExtractionService;
import ch.post.it.evoting.verifier.backend.tools.TranslationHelper;
import ch.post.it.evoting.verifier.protocol.setup.SetupVerificationSuite;
import ch.post.it.evoting.verifier.protocol.setup.SetupVerificationTest;

@DisplayName("VerifyPrimesMappingTableConsistencyService with")
class VerifyPrimesMappingTableConsistencyServiceTest extends SetupVerificationTest {

	private static VerifyPrimesMappingTableConsistency verifyPrimesMappingTableConsistency;

	@BeforeAll
	static void setupAll() {
		verifyPrimesMappingTableConsistency = spy(VerifyPrimesMappingTableConsistency.class);

		verification = new VerifyPrimesMappingTableConsistencyService(electionDataExtractionService, verifyPrimesMappingTableConsistency,
				resultPublisherServiceMock);
	}

	@BeforeEach
	void setUp() {
		reset(verifyPrimesMappingTableConsistency);
	}

	@Test
	@DisplayName("valid input files is successful")
	void verifyOk() {
		final VerificationResult verificationResult = verification.verify(datasetPath);

		final VerificationResult expectedResult = VerificationResult.success(verification.getVerificationDefinition());
		assertEquals(expectedResult, verificationResult);
	}

	@Test
	@DisplayName("different presentation group position across verification card sets is successful")
	void verifyOkDifferentPresentationGroupPosition() {
		final Configuration electionEventConfiguration = electionDataExtractionService.getCantonConfig(datasetPath);
		final Configuration modifiedElectionEventConfiguration = turnAllPresentationGroupsIntoAbstentionGroups(electionEventConfiguration);
		final ElectionEventContextPayload electionEventContextPayload = electionDataExtractionService.getElectionEventContextPayload(datasetPath);
		final ElectionEventContext electionEventContext = electionEventContextPayload.getElectionEventContext();
		final ImmutableList<VerificationCardSetContext> verificationCardSetContexts = electionEventContext.verificationCardSetContexts();
		final ImmutableList<VerificationCardSetContext> verificationCardSetContextsModified = differentPresentationGroupPositions(
				verificationCardSetContexts, electionEventConfiguration, electionEventContextPayload);

		final ElectionDataExtractionService extractionServiceSpy = spy(electionDataExtractionService);
		final ElectionEventContext electionEventContextSpy = spy(electionEventContext);

		doReturn(verificationCardSetContextsModified).when(electionEventContextSpy).verificationCardSetContexts();
		doReturn(electionEventContextSpy).when(extractionServiceSpy).getElectionEventContext(datasetPath);
		doReturn(modifiedElectionEventConfiguration).when(extractionServiceSpy).getCantonConfig(datasetPath);

		final VerifyPrimesMappingTableConsistencyService verifyPrimesMappingTableConsistencyService = new VerifyPrimesMappingTableConsistencyService(
				extractionServiceSpy, verifyPrimesMappingTableConsistency, resultPublisherServiceMock);
		final VerificationResult verificationResult = verifyPrimesMappingTableConsistencyService.verify(datasetPath);

		final VerificationResult expectedResult = VerificationResult.success(verification.getVerificationDefinition());
		assertEquals(expectedResult, verificationResult);
	}

	@Test
	@DisplayName("encoded voting options exchanged between actual voting options in one verification card set fails")
	void verifyNokExchangedActualVotingOptions() {
		final ElectionEventContext electionEventContext = electionDataExtractionService.getElectionEventContext(datasetPath);
		final ImmutableList<VerificationCardSetContext> verificationCardSetContexts = electionEventContext.verificationCardSetContexts();
		final VerificationCardSetContext verificationCardSetContextWithPermutation = permuteActualVotingOptions(verificationCardSetContexts.get(0));
		final ImmutableList<VerificationCardSetContext> verificationCardSetContextsModified = ImmutableList.of(
						verificationCardSetContextWithPermutation)
				.append(verificationCardSetContexts.subList(1, verificationCardSetContexts.size()));

		final VerifyPrimesMappingTableConsistencyService verifyPrimesMappingTableConsistencyService = getVerifyPrimesMappingTableConsistencyService(
				electionEventContext, verificationCardSetContextsModified);
		final VerificationResult verificationResult = verifyPrimesMappingTableConsistencyService.verify(datasetPath);

		final VerificationResult expectedResult = VerificationResult.failure(verification.getVerificationDefinition(),
				TranslationHelper.getFromResourceBundle(SetupVerificationSuite.RESOURCE_BUNDLE_NAME, "setup.verification313.nok.message"));
		assertEquals(expectedResult, verificationResult);
	}

	@Test
	@DisplayName("actual voting option absent from the configuration fails")
	void verifyNokActualVotingOptionNotInConfig() {
		final ElectionEventContext electionEventContext = electionDataExtractionService.getElectionEventContext(datasetPath);
		final ImmutableList<VerificationCardSetContext> verificationCardSetContexts = electionEventContext.verificationCardSetContexts();
		final ImmutableList<VerificationCardSetContext> verificationCardSetContextsModified = addNewActualVotingOption(verificationCardSetContexts);

		final VerifyPrimesMappingTableConsistencyService verifyPrimesMappingTableConsistencyService = getVerifyPrimesMappingTableConsistencyService(
				electionEventContext, verificationCardSetContextsModified);
		final VerificationResult verificationResult = verifyPrimesMappingTableConsistencyService.verify(datasetPath);

		final VerificationResult expectedResult = VerificationResult.failure(verification.getVerificationDefinition(),
				TranslationHelper.getFromResourceBundle(SetupVerificationSuite.RESOURCE_BUNDLE_NAME, "setup.verification313.nok.message"));
		assertEquals(expectedResult, verificationResult);
	}

	@Test
	@DisplayName("actual voting option mapped to two different encoded voting options fails")
	void verifyNokActualVotingOptionMapsToTwoDifferentEncodedVotingOptions() {
		final ElectionEventContextPayload electionEventContextPayload = electionDataExtractionService.getElectionEventContextPayload(datasetPath);
		final ElectionEventContext electionEventContext = electionEventContextPayload.getElectionEventContext();
		final ImmutableList<VerificationCardSetContext> verificationCardSetContexts = electionEventContext.verificationCardSetContexts();
		final ImmutableList<VerificationCardSetContext> verificationCardSetContextsModified = mapToTwoDifferentEncodedVotingOptions(
				electionEventContextPayload.getSmallPrimes(), verificationCardSetContexts);

		final VerifyPrimesMappingTableConsistencyService verifyPrimesMappingTableConsistencyService = getVerifyPrimesMappingTableConsistencyService(
				electionEventContext, verificationCardSetContextsModified);
		final VerificationResult verificationResult = verifyPrimesMappingTableConsistencyService.verify(datasetPath);

		final VerificationResult expectedResult = VerificationResult.failure(verification.getVerificationDefinition(),
				TranslationHelper.getFromResourceBundle(SetupVerificationSuite.RESOURCE_BUNDLE_NAME, "setup.verification313.nok.message"));
		assertEquals(expectedResult, verificationResult);
	}

	@Test
	@DisplayName("encoded voting option mapped to two different actual voting options fails")
	void verifyNokEncodedVotingOptionMapsToTwoDifferentActualVotingOptions() {
		final ElectionEventContextPayload electionEventContextPayload = electionDataExtractionService.getElectionEventContextPayload(datasetPath);
		final ElectionEventContext electionEventContext = electionEventContextPayload.getElectionEventContext();
		final ImmutableList<VerificationCardSetContext> verificationCardSetContexts = electionEventContext.verificationCardSetContexts();
		final ImmutableList<VerificationCardSetContext> verificationCardSetContextsModified = mapToTwoDifferentActualVotingOptions(
				verificationCardSetContexts);

		final VerifyPrimesMappingTableConsistencyService verifyPrimesMappingTableConsistencyService = getVerifyPrimesMappingTableConsistencyService(
				electionEventContext, verificationCardSetContextsModified);
		final VerificationResult verificationResult = verifyPrimesMappingTableConsistencyService.verify(datasetPath);

		final VerificationResult expectedResult = VerificationResult.failure(verification.getVerificationDefinition(),
				TranslationHelper.getFromResourceBundle(SetupVerificationSuite.RESOURCE_BUNDLE_NAME, "setup.verification313.nok.message"));
		assertEquals(expectedResult, verificationResult);
	}

	@Test
	@DisplayName("same pTable for different domains of influence fails")
	void verifyNokSamePTableForDifferentDomainsOfInfluence() {
		final ElectionEventContextPayload electionEventContextPayload = electionDataExtractionService.getElectionEventContextPayload(datasetPath);
		final ElectionEventContext electionEventContext = electionEventContextPayload.getElectionEventContext();
		final ImmutableList<VerificationCardSetContext> verificationCardSetContexts = electionEventContext.verificationCardSetContexts();
		final ImmutableList<VerificationCardSetContext> verificationCardSetContextsModified = samePTableDifferentDoi(verificationCardSetContexts);

		final VerifyPrimesMappingTableConsistencyService verifyPrimesMappingTableConsistencyService = getVerifyPrimesMappingTableConsistencyService(
				electionEventContext, verificationCardSetContextsModified);
		final VerificationResult verificationResult = verifyPrimesMappingTableConsistencyService.verify(datasetPath);

		final VerificationResult expectedResult = VerificationResult.failure(verification.getVerificationDefinition(),
				TranslationHelper.getFromResourceBundle(SetupVerificationSuite.RESOURCE_BUNDLE_NAME, "setup.verification313.nok.message"));
		assertEquals(expectedResult, verificationResult);
	}

	@Test
	@DisplayName("swapped pTable between two verification card sets with different domains on influence fails")
	void verifyNokSwappedPTableBetweenTwoVerificationCardSets() {
		final ElectionEventContextPayload electionEventContextPayload = electionDataExtractionService.getElectionEventContextPayload(datasetPath);
		final ElectionEventContext electionEventContext = electionEventContextPayload.getElectionEventContext();
		final ImmutableList<VerificationCardSetContext> verificationCardSetContexts = electionEventContext.verificationCardSetContexts();
		final ImmutableList<VerificationCardSetContext> verificationCardSetContextsModified = swapPTables(verificationCardSetContexts);

		final VerifyPrimesMappingTableConsistencyService verifyPrimesMappingTableConsistencyService = getVerifyPrimesMappingTableConsistencyService(
				electionEventContext, verificationCardSetContextsModified);
		final VerificationResult verificationResult = verifyPrimesMappingTableConsistencyService.verify(datasetPath);

		final VerificationResult expectedResult = VerificationResult.failure(verification.getVerificationDefinition(),
				TranslationHelper.getFromResourceBundle(SetupVerificationSuite.RESOURCE_BUNDLE_NAME, "setup.verification313.nok.message"));
		assertEquals(expectedResult, verificationResult);
	}

	private ImmutableList<VerificationCardSetContext> differentPresentationGroupPositions(
			final ImmutableList<VerificationCardSetContext> verificationCardSetContexts, final Configuration electionEventConfiguration,
			final ElectionEventContextPayload electionEventContextPayload) {
		final AtomicInteger index = new AtomicInteger(0);
		final HashMap<String, Integer> actualVotingOptionIndexMap = new HashMap<>();
		return verificationCardSetContexts.stream()
				.map(verificationCardSetContext -> {
					final ImmutableList<PartialPrimesMappingTableEntry> partialPrimesMappingTableEntries = PartialPrimesMappingTableEntryBuilder.create(
							electionEventConfiguration, verificationCardSetContext.getElectoralModelContext().domainsOfInfluence());

					final PrimesMappingTable primesMappingTable = PrimesMappingTable.from(partialPrimesMappingTableEntries.stream()
							.map(partialPrimesMappingTableEntry -> {
								final ActualVotingOption actualVotingOption = partialPrimesMappingTableEntry.actualVotingOption();

								// Ensure that the same actual voting option across different verification card sets maps to the same encoded voting option.
								actualVotingOptionIndexMap.putIfAbsent(actualVotingOption.value(), index.getAndIncrement());

								return new PrimesMappingTableEntry(
										actualVotingOption,
										electionEventContextPayload.getSmallPrimes().get(actualVotingOptionIndexMap.get(actualVotingOption.value())),
										partialPrimesMappingTableEntry.semanticInformation(),
										partialPrimesMappingTableEntry.correctnessInformation());
							})
							.collect(ImmutableList.toImmutableList()));

					return buildWithPrimesMappingTable(verificationCardSetContext, primesMappingTable);
				})
				.collect(toImmutableList());
	}

	private VerificationCardSetContext permuteActualVotingOptions(final VerificationCardSetContext verificationCardSetContext) {
		final PrimesMappingTable primesMappingTable = verificationCardSetContext.getPrimesMappingTable();
		final GroupVector<PrimesMappingTableEntry, GqGroup> pTable = primesMappingTable.pTable();
		final PrimesMappingTableEntry entry0 = pTable.getFirst();
		PrimesMappingTableEntry entry1;
		int i = 0;
		do {
			i++;
			entry1 = pTable.get(i);
		} while (entry1.actualVotingOption().equals(entry0.actualVotingOption()));

		final PrimesMappingTableEntry permutedEntry0 = new PrimesMappingTableEntry(entry0.actualVotingOption(),
				entry1.encodedVotingOption(), entry0.semanticInformation(), entry0.correctnessInformation());
		final PrimesMappingTableEntry permutedEntry1 = new PrimesMappingTableEntry(entry1.actualVotingOption(),
				entry0.encodedVotingOption(), entry1.semanticInformation(), entry1.correctnessInformation());

		final List<PrimesMappingTableEntry> permutedPTableList = new ArrayList<>(pTable.size());
		permutedPTableList.add(permutedEntry0);
		for (int j = 1; j < pTable.size(); j++) {
			if (j != i) {
				permutedPTableList.add(pTable.get(j));
			} else {
				permutedPTableList.add(permutedEntry1);
			}
		}
		final PrimesMappingTable permutedPrimesMappingTable = PrimesMappingTable.from(ImmutableList.from(permutedPTableList));

		return buildWithPrimesMappingTable(verificationCardSetContext, permutedPrimesMappingTable);
	}

	private ImmutableList<VerificationCardSetContext> addNewActualVotingOption(
			final ImmutableList<VerificationCardSetContext> verificationCardSetContexts) {
		final PrimeGqElement encodedVotingOption = verificationCardSetContexts.get(0).getPrimesMappingTable().pTable().getFirst()
				.encodedVotingOption();
		return verificationCardSetContexts.stream()
				.map(verificationCardSetContext -> {
					final PrimesMappingTable primesMappingTable = verificationCardSetContext.getPrimesMappingTable();
					if (primesMappingTable.pTable().stream().anyMatch(entry -> entry.encodedVotingOption().equals(encodedVotingOption))) {
						final Map<Boolean, ImmutableList<PrimesMappingTableEntry>> toModify = primesMappingTable.pTable().stream()
								.collect(Collectors.partitioningBy(entry -> entry.encodedVotingOption().equals(encodedVotingOption),
										toImmutableList()));
						final PrimesMappingTableEntry pTable = toModify.get(true).stream().collect(MoreCollectors.onlyElement());
						final PrimesMappingTableEntry newEntry = new PrimesMappingTableEntry(
								new ActualVotingOption("newActualVotingOption|NotInConfig"),
								pTable.encodedVotingOption(), pTable.semanticInformation(), pTable.correctnessInformation());

						final ImmutableList<PrimesMappingTableEntry> pTableWithNewEntry = ImmutableList.of(newEntry)
								.append(toModify.get(false));
						final PrimesMappingTable notInConfigPrimesMappingTable = PrimesMappingTable.from(pTableWithNewEntry);

						return buildWithPrimesMappingTable(verificationCardSetContext, notInConfigPrimesMappingTable);
					}
					return verificationCardSetContext;
				}).collect(toImmutableList());
	}

	private ImmutableList<VerificationCardSetContext> mapToTwoDifferentEncodedVotingOptions(final GroupVector<PrimeGqElement, GqGroup> smallPrimes,
			final ImmutableList<VerificationCardSetContext> verificationCardSetContexts) {
		// Choose a new prime that's not in any pTable
		final PrimeGqElement primeNotInPTables = smallPrimes.get(smallPrimes.size() - 1);

		// Choose any pTable to modify
		final int chosenVerificationCardSetContextIndex = 0;
		final VerificationCardSetContext verificationCardSetContext = verificationCardSetContexts.get(chosenVerificationCardSetContextIndex);
		final GroupVector<PrimesMappingTableEntry, GqGroup> pTable = verificationCardSetContext.getPrimesMappingTable().pTable();

		// Choose a voting option that does not represent a blank voting option
		final int chosenPTableIndex = 2;
		final PrimesMappingTableEntry pTableEntry = pTable.get(chosenPTableIndex);
		final ImmutableList<PrimesMappingTableEntry> pTableModified = IntStream.range(0, pTable.size())
				.mapToObj(i -> (i == chosenPTableIndex)
						? new PrimesMappingTableEntry(pTableEntry.actualVotingOption(), primeNotInPTables, pTableEntry.semanticInformation(),
						pTableEntry.correctnessInformation())
						: pTable.get(i)
				).collect(toImmutableList());

		return IntStream.range(0, verificationCardSetContexts.size())
				.mapToObj(i -> (i == chosenVerificationCardSetContextIndex)
						? buildWithPrimesMappingTable(verificationCardSetContext, PrimesMappingTable.from(pTableModified))
						: verificationCardSetContexts.get(i))
				.collect(toImmutableList());
	}

	private ImmutableList<VerificationCardSetContext> mapToTwoDifferentActualVotingOptions(
			final ImmutableList<VerificationCardSetContext> verificationCardSetContexts) {
		// Choose a new prime that's not in any pTable
		final ActualVotingOption actualVotingOptionNotInPTables = new ActualVotingOption("actualVO|notInPTables");

		// Choose any pTable to modify
		final int chosenVerificationCardSetContextIndex = 0;
		final VerificationCardSetContext verificationCardSetContext = verificationCardSetContexts.get(chosenVerificationCardSetContextIndex);
		final GroupVector<PrimesMappingTableEntry, GqGroup> pTable = verificationCardSetContext.getPrimesMappingTable().pTable();

		// Choose a voting option that does not represent a blank voting option
		final int chosenPTableIndex = 2;
		final PrimesMappingTableEntry pTableEntry = pTable.get(chosenPTableIndex);
		final ImmutableList<PrimesMappingTableEntry> pTableModified = IntStream.range(0, pTable.size())
				.mapToObj(i -> (i == chosenPTableIndex)
						?
						new PrimesMappingTableEntry(actualVotingOptionNotInPTables, pTableEntry.encodedVotingOption(),
								pTableEntry.semanticInformation(),
								pTableEntry.correctnessInformation())
						:
						pTable.get(i)
				).collect(toImmutableList());

		return IntStream.range(0, verificationCardSetContexts.size())
				.mapToObj(i -> (i == chosenVerificationCardSetContextIndex)
						? buildWithPrimesMappingTable(verificationCardSetContext, PrimesMappingTable.from(pTableModified))
						: verificationCardSetContexts.get(i))
				.collect(toImmutableList());
	}

	private ImmutableList<VerificationCardSetContext> samePTableDifferentDoi(
			final ImmutableList<VerificationCardSetContext> verificationCardSetContexts) {
		final PrimesMappingTable primesMappingTable = verificationCardSetContexts.getFirst().getPrimesMappingTable();
		return verificationCardSetContexts.stream()
				.map(verificationCardSetContext -> buildWithPrimesMappingTable(verificationCardSetContext, primesMappingTable))
				.collect(toImmutableList());
	}

	private ImmutableList<VerificationCardSetContext> swapPTables(
			final ImmutableList<VerificationCardSetContext> verificationCardSetContexts) {
		final VerificationCardSetContext firstVerificationCardSetContext = verificationCardSetContexts.getFirst();
		final VerificationCardSetContext otherVerificationCardSetContext = verificationCardSetContexts.stream()
				.filter(verificationCardSetContext -> !verificationCardSetContext.getElectoralModelContext().domainsOfInfluence()
						.equals(firstVerificationCardSetContext.getElectoralModelContext().domainsOfInfluence()))
				.findFirst()
				.orElseGet(verificationCardSetContexts::getLast);
		return verificationCardSetContexts.stream()
				.map(verificationCardSetContext -> {
					if (verificationCardSetContext.getVerificationCardSetId().equals(firstVerificationCardSetContext.getVerificationCardSetId())) {
						return buildWithPrimesMappingTable(verificationCardSetContext, otherVerificationCardSetContext.getPrimesMappingTable());
					} else if (verificationCardSetContext.getVerificationCardSetId()
							.equals(otherVerificationCardSetContext.getVerificationCardSetId())) {
						return buildWithPrimesMappingTable(verificationCardSetContext, firstVerificationCardSetContext.getPrimesMappingTable());
					} else {
						return verificationCardSetContext;
					}
				})
				.collect(toImmutableList());
	}

	private Configuration turnAllPresentationGroupsIntoAbstentionGroups(final Configuration electionEventConfiguration) {
		final ImmutableMap<String, Integer> numberOfAbstentionPositionsByElection = electionEventConfiguration.getContest().getElectionGroup()
				.stream()
				.map(ElectionGroupType::getElectionInformation)
				.flatMap(List::stream)
				.collect(ImmutableMap.toImmutableMap(
						electionInformation -> electionInformation.getElection().getElectionIdentification(),
						electionInformation -> electionInformation.getElection().getNumberOfMandates() + (electionInformation.getList()
								.isEmpty() ? 0 : 1)
				));

		final ImmutableMap<String, Integer> numberOfAbstentionPositionsByVote = electionEventConfiguration.getContest().getVoteInformation()
				.stream()
				.map(VoteInformationType::getVote)
				.collect(ImmutableMap.toImmutableMap(
						VoteType::getVoteIdentification,
						vote -> vote.getBallot().stream()
								.map(ballot -> (ballot.getStandardBallot() != null ? 1 : 0) +
										(ballot.getVariantBallot() != null ?
												ballot.getVariantBallot().getStandardQuestion().size() +
														ballot.getVariantBallot().getTieBreakQuestion().size() :
												0)
								).reduce(0, Integer::sum)
				));

		electionEventConfiguration.getContest()
				.getPresentationGroups()
				.getPresentationGroup()
				.forEach(presentationGroupType -> {
					presentationGroupType.setAbstentionAllowed(true);
					if (presentationGroupType.getElectionGroups() != null) {
						presentationGroupType.getElectionGroups().getElectionGroup()
								.stream()
								.map(PresentationGroupElectionGroupType::getElections)
								.flatMap(List::stream)
								.map(PresentationGroupElectionsType::getElection)
								.flatMap(List::stream)
								.forEach(presentationGroupElection -> {
									final String electionIdentification = presentationGroupElection.getElectionIdentification();
									final int numberOfAbstentionPositions = numberOfAbstentionPositionsByElection.get(electionIdentification);
									final List<AbstentionPositionType> abstentionPositions = IntStream.range(0, numberOfAbstentionPositions)
											.mapToObj(i -> new AbstentionPositionType()
													.withAbstentionPositionIdentification(UUID.randomUUID().toString())
													.withPosition(i + 1))
											.toList();
									presentationGroupElection.setAbstentionPositions(
											new AbstentionPositionsType().withAbstentionPosition(abstentionPositions)
									);
								});
					}
					if (presentationGroupType.getVotes() != null) {
						presentationGroupType.getVotes().getVote()
								.forEach(presentationGroupVote -> {
									final String voteIdentification = presentationGroupVote.getVoteIdentification();
									final int numberOfAbstentionPositions = numberOfAbstentionPositionsByVote.get(voteIdentification);
									final List<AbstentionPositionType> abstentionPositions = IntStream.range(0, numberOfAbstentionPositions)
											.mapToObj(i -> new AbstentionPositionType()
													.withAbstentionPositionIdentification(UUID.randomUUID().toString())
													.withPosition(i + 1))
											.toList();
									presentationGroupVote.setAbstentionPositions(
											new AbstentionPositionsType().withAbstentionPosition(abstentionPositions)
									);
								});
					}
				});

		return electionEventConfiguration;
	}

	private VerificationCardSetContext buildWithPrimesMappingTable(final VerificationCardSetContext verificationCardSetContext,
			final PrimesMappingTable primesMappingTable) {
		return new VerificationCardSetContext.Builder()
				.setVerificationCardSetId(verificationCardSetContext.getVerificationCardSetId())
				.setVerificationCardSetAlias(verificationCardSetContext.getVerificationCardSetAlias())
				.setVerificationCardSetDescription(verificationCardSetContext.getVerificationCardSetDescription())
				.setBallotBoxId(verificationCardSetContext.getBallotBoxId())
				.setBallotBoxStartTime(verificationCardSetContext.getBallotBoxStartTime())
				.setBallotBoxFinishTime(verificationCardSetContext.getBallotBoxFinishTime())
				.setTestBallotBox(verificationCardSetContext.isTestBallotBox())
				.setNumberOfEligibleVoters(verificationCardSetContext.getNumberOfEligibleVoters())
				.setGracePeriod(verificationCardSetContext.getGracePeriod())
				.setPrimesMappingTable(primesMappingTable)
				.setElectoralModelContext(verificationCardSetContext.getElectoralModelContext())
				.build();
	}

	private VerifyPrimesMappingTableConsistencyService getVerifyPrimesMappingTableConsistencyService(
			final ElectionEventContext electionEventContext,
			final ImmutableList<VerificationCardSetContext> verificationCardSetContextsModified) {
		final ElectionDataExtractionService extractionServiceSpy = spy(electionDataExtractionService);
		final ElectionEventContext electionEventContextSpy = spy(electionEventContext);

		doReturn(verificationCardSetContextsModified).when(electionEventContextSpy).verificationCardSetContexts();
		doReturn(electionEventContextSpy).when(extractionServiceSpy).getElectionEventContext(datasetPath);

		return new VerifyPrimesMappingTableConsistencyService(extractionServiceSpy, verifyPrimesMappingTableConsistency,
				resultPublisherServiceMock);
	}
}
