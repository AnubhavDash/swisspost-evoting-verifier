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

import static ch.post.it.evoting.evotinglibraries.domain.validations.Validations.validateUUID;
import static com.google.common.base.Preconditions.checkArgument;
import static com.google.common.base.Preconditions.checkNotNull;

import com.google.common.collect.MoreCollectors;

import ch.post.it.evoting.cryptoprimitives.elgamal.ElGamalMultiRecipientPublicKey;
import ch.post.it.evoting.cryptoprimitives.math.GqGroup;
import ch.post.it.evoting.evotinglibraries.domain.election.ElectionEventContext;
import ch.post.it.evoting.evotinglibraries.domain.election.NumberOfSelectionsVector;
import ch.post.it.evoting.evotinglibraries.domain.election.PresentationGroupsVector;
import ch.post.it.evoting.evotinglibraries.domain.election.PrimesMappingTable;
import ch.post.it.evoting.evotinglibraries.domain.election.SetupComponentPublicKeys;
import ch.post.it.evoting.evotinglibraries.domain.election.VerificationCardSetContext;

/**
 * Regroups the context values needed by the VerifyTallyControlComponentBallotBox algorithm.
 *
 * <ul>
 *     <li>(p, q, g), the encryption group. Non-null.</li>
 *     <li>ee, the election event id. Non-null and a valid UUID.</li>
 *     <li>bb, the ballot box id. Non-null and a valid UUID.</li>
 *     <li>N<sub>E</sub>, the number of eligible voters. Strictly positive.</li>
 *     <li>pTable, the primes mapping table. Non-null.</li>
 *     <li>&psi;, the number of selections vector. Not null</li>
 *     <li>pg, the presentation groups. Not null.</li>
 *     <li>EB<sub>pk</sub>, the electoral board public key. Non-null.</li>
 * </ul>
 */
public class VerifyTallyControlComponentBallotBoxContext {

	private final GqGroup encryptionGroup;
	private final String electionEventId;
	private final String ballotBoxId;
	private final int numberOfEligibleVoters;
	private final PrimesMappingTable primesMappingTable;
	private final NumberOfSelectionsVector numberOfSelectionsVector;
	private final PresentationGroupsVector presentationGroupsVector;
	private final ElGamalMultiRecipientPublicKey electoralBoardPublicKey;

	private VerifyTallyControlComponentBallotBoxContext(final String electionEventId, final String ballotBoxId,
			final ElectionEventContext electionEventContext, final SetupComponentPublicKeys setupComponentPublicKeys) {
		checkNotNull(electionEventContext);
		checkNotNull(setupComponentPublicKeys);

		this.electionEventId = validateUUID(electionEventId);
		this.ballotBoxId = validateUUID(ballotBoxId);
		final VerificationCardSetContext verificationCardSetContext = electionEventContext.verificationCardSetContexts().stream()
				.filter(vcsContext -> vcsContext.getBallotBoxId().equals(ballotBoxId))
				.collect(MoreCollectors.onlyElement());
		// The constructor of VerificationCardSetContext ensures the number of eligible voters is strictly positive.
		this.numberOfEligibleVoters = verificationCardSetContext.getNumberOfEligibleVoters();
		this.primesMappingTable = verificationCardSetContext.getPrimesMappingTable();
		this.encryptionGroup = primesMappingTable.getEncryptionGroup();
		this.numberOfSelectionsVector = verificationCardSetContext.getElectoralModelContext().numberOfSelectionsVector();
		this.presentationGroupsVector = verificationCardSetContext.getElectoralModelContext().presentationGroupsVector();
		this.electoralBoardPublicKey = setupComponentPublicKeys.electoralBoardPublicKey();

		checkArgument(encryptionGroup.equals(electoralBoardPublicKey.getGroup()));
	}

	public GqGroup getEncryptionGroup() {
		return encryptionGroup;
	}

	public String getElectionEventId() {
		return electionEventId;
	}

	public String getBallotBoxId() {
		return ballotBoxId;
	}

	public int getNumberOfEligibleVoters() {
		return numberOfEligibleVoters;
	}

	public PrimesMappingTable getPrimesMappingTable() {
		return primesMappingTable;
	}

	public NumberOfSelectionsVector getNumberOfSelectionsVector() {
		return numberOfSelectionsVector;
	}

	public PresentationGroupsVector getPresentationGroupsVector() {
		return presentationGroupsVector;
	}

	public ElGamalMultiRecipientPublicKey getElectoralBoardPublicKey() {
		return electoralBoardPublicKey;
	}

	public static class Builder {

		private String electionEventId;
		private String ballotBoxId;
		private ElectionEventContext electionEventContext;
		private SetupComponentPublicKeys setupComponentPublicKeys;

		public Builder setElectionEventId(final String electionEventId) {
			this.electionEventId = electionEventId;
			return this;
		}

		public Builder setBallotBoxId(final String ballotBoxId) {
			this.ballotBoxId = ballotBoxId;
			return this;
		}

		public Builder setElectionEventContext(final ElectionEventContext electionEventContext) {
			this.electionEventContext = electionEventContext;
			return this;
		}

		public Builder setSetupComponentPublicKeys(final SetupComponentPublicKeys setupComponentPublicKeys) {
			this.setupComponentPublicKeys = setupComponentPublicKeys;
			return this;
		}

		public VerifyTallyControlComponentBallotBoxContext build() {
			return new VerifyTallyControlComponentBallotBoxContext(electionEventId, ballotBoxId, electionEventContext, setupComponentPublicKeys);
		}
	}
}
