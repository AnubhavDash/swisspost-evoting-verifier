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

import java.util.Set;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import ch.post.it.evoting.cryptoprimitives.collection.ImmutableList;
import ch.post.it.evoting.cryptoprimitives.collection.ImmutableMap;
import ch.post.it.evoting.cryptoprimitives.collection.ImmutableSet;
import ch.post.it.evoting.cryptoprimitives.math.GroupVector;
import ch.post.it.evoting.cryptoprimitives.math.PrimeGqElement;
import ch.post.it.evoting.evotinglibraries.domain.election.ActualVotingOption;
import ch.post.it.evoting.evotinglibraries.domain.election.ElectionEventContext;
import ch.post.it.evoting.evotinglibraries.domain.election.PartialPrimesMappingTableEntry;
import ch.post.it.evoting.evotinglibraries.domain.election.PrimesMappingTable;
import ch.post.it.evoting.evotinglibraries.domain.election.VerificationCardSetContext;
import ch.post.it.evoting.evotinglibraries.xml.primesmappingtable.PartialPrimesMappingTableEntryBuilder;
import ch.post.it.evoting.evotinglibraries.xml.xmlns.evotingconfig.AuthorizationObjectType;
import ch.post.it.evoting.evotinglibraries.xml.xmlns.evotingconfig.AuthorizationType;
import ch.post.it.evoting.evotinglibraries.xml.xmlns.evotingconfig.Configuration;
import ch.post.it.evoting.evotinglibraries.xml.xmlns.evotingconfig.DomainOfInfluenceType;

@Component
public class VerifyPrimesMappingTableConsistency {

	private static final Logger LOGGER = LoggerFactory.getLogger(VerifyPrimesMappingTableConsistency.class);

	/**
	 * Verifies that all PrimesMappingTables of the given Election Event Context are consistent.
	 * <ul>
	 *     <li>The mapping of actual voting options v<sub>i</sub> to encoded voting options p&#771;<sub>i</sub> must be bijective.</li>
	 *     <li>The list of actual voting options, semantic information and correctness information must be equal to the list derived from the configuration XML.</li>
	 * </ul>
	 *
	 * @param electionEventContext       the {@link ElectionEventContext}, containing one {@link PrimesMappingTable} per verification card set. Must
	 *                                   be non-null.
	 * @param electionEventConfiguration the configuration XML. Must be non-null.
	 * @return {@code true} if the PrimesMappingTables are consistent, {@code false} otherwise
	 */
	public boolean verifyPrimesMappingTableConsistency(final ElectionEventContext electionEventContext,
			final Configuration electionEventConfiguration) {
		checkNotNull(electionEventContext);
		checkNotNull(electionEventConfiguration);
		// The PrimesMappingTable constructor ensures that the pTable is not empty.
		final Set<String> authorizationIdentifications = electionEventConfiguration.getAuthorizations().getAuthorization().stream()
				.map(AuthorizationType::getAuthorizationIdentification)
				.collect(Collectors.toSet());
		final Set<String> electionEventContextAuthorizationIdentifications = electionEventContext.verificationCardSetContexts().stream()
				.map(VerificationCardSetContext::getAuthorizationIdentification)
				.collect(Collectors.toSet());
		checkArgument(authorizationIdentifications.equals(electionEventContextAuthorizationIdentifications),
				"The authorization identifications in the Election Event Context do not match those in the configuration XML.");

		// Operation.

		// Global consistency check of the bijection of actual voting options to encoded voting options.
		final boolean bijectiveMappingOfUnionOfAllVerificationCardSets = verifyBijectiveMappingOfUnion(electionEventContext);

		// Verification card set specific consistency check between Election Event Context and configuration XML.
		final ImmutableMap<String, ImmutableList<String>> domainOfInfluencePerAuthorization = electionEventConfiguration.getAuthorizations()
				.getAuthorization().stream()
				.collect(toImmutableMap(
						AuthorizationType::getAuthorizationIdentification,
						a -> a.getAuthorizationObject().stream()
								.map(AuthorizationObjectType::getDomainOfInfluence)
								.map(DomainOfInfluenceType::getDomainOfInfluenceIdentification)
								.collect(toImmutableList())
				));
		final boolean equalToConfigurationForEachVerificationCardSet = electionEventContext.verificationCardSetContexts().stream()
				.map(verificationCardSetContext -> verifyEqualToConfiguration(verificationCardSetContext, domainOfInfluencePerAuthorization,
						electionEventConfiguration))
				.reduce(Boolean::logicalAnd)
				.orElse(Boolean.FALSE);

		return bijectiveMappingOfUnionOfAllVerificationCardSets && equalToConfigurationForEachVerificationCardSet;
	}

	/**
	 * Verifies that, given the union of the primes mapping tables of all verification card sets, the mapping of actual voting option v<sub>i</sub> to
	 * encoded voting option p&#771;<sub>i</sub> is bijective.
	 */
	private boolean verifyBijectiveMappingOfUnion(final ElectionEventContext electionEventContext) {

		record VotingOptionsPair(ActualVotingOption actualVotingOption, PrimeGqElement encodedVotingOption) {
		}

		final ImmutableSet<VotingOptionsPair> votingOptionsPairs = electionEventContext.verificationCardSetContexts().stream()
				.map(VerificationCardSetContext::getPrimesMappingTable)
				.map(PrimesMappingTable::pTable)
				.flatMap(GroupVector::stream)
				.map(primesMappingTableEntry -> new VotingOptionsPair(
						primesMappingTableEntry.actualVotingOption(),
						primesMappingTableEntry.encodedVotingOption())
				).collect(toImmutableSet());

		final ImmutableSet<ActualVotingOption> actualVotingOptions = votingOptionsPairs.stream()
				.map(VotingOptionsPair::actualVotingOption)
				.collect(toImmutableSet());

		final ImmutableSet<PrimeGqElement> encodedVotingOptions = votingOptionsPairs.stream()
				.map(VotingOptionsPair::encodedVotingOption)
				.collect(toImmutableSet());

		final boolean bijectiveMapping = votingOptionsPairs.size() == actualVotingOptions.size() &&
				votingOptionsPairs.size() == encodedVotingOptions.size();
		if (!bijectiveMapping) {
			LOGGER.error(
					"The mapping of the actual voting options and encoded voting options is not bijective in the union of the primes mapping tables of all verification card sets.");
		}
		return bijectiveMapping;
	}

	/**
	 * Verifies that the actual voting options, semantic information and correctness information in the pTable are equal to the derived list from the
	 * configuration XML for the corresponding authorization, for a given verification card set.
	 */
	private boolean verifyEqualToConfiguration(final VerificationCardSetContext verificationCardSetContext,
			final ImmutableMap<String, ImmutableList<String>> domainOfInfluencePerAuthorization, final Configuration electionEventConfiguration) {

		final ImmutableList<String> domainsOfInfluence = domainOfInfluencePerAuthorization.get(
				verificationCardSetContext.getAuthorizationIdentification());

		final ImmutableSet<PartialPrimesMappingTableEntry> configurationPartialPrimesMappingTableEntries = PartialPrimesMappingTableEntryBuilder.create(
						electionEventConfiguration, domainsOfInfluence)
				.stream()
				.collect(toImmutableSet());

		final ImmutableSet<PartialPrimesMappingTableEntry> actualPartialPrimesMappingTableEntries = verificationCardSetContext.getPrimesMappingTable()
				.pTable()
				.stream()
				.map(primesMappingTableEntry -> new PartialPrimesMappingTableEntry(primesMappingTableEntry.actualVotingOption(),
						primesMappingTableEntry.semanticInformation(), primesMappingTableEntry.correctnessInformation()))
				.collect(toImmutableSet());

		final boolean equalToConfiguration = actualPartialPrimesMappingTableEntries.equals(configurationPartialPrimesMappingTableEntries);
		if (!equalToConfiguration) {
			LOGGER.error(
					"The actual voting options, semantic information and correctness information do not correspond to the derived list from the configuration XML for the corresponding authorization. [verificationCardSetId: {}]",
					verificationCardSetContext.getVerificationCardSetId());
		}

		return equalToConfiguration;
	}
}
