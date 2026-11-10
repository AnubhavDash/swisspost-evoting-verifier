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
package ch.post.it.evoting.verifier.backend.tools.path;

import static com.google.common.base.Preconditions.checkArgument;
import static com.google.common.base.Preconditions.checkNotNull;
import static com.google.common.base.Preconditions.checkState;

import java.nio.file.Path;

import ch.post.it.evoting.cryptoprimitives.collection.ImmutableList;

public class PathNode {

	private final Path firstPath;
	private final ImmutableList<Path> paths;

	/**
	 * Builds a path node with the provided paths.
	 *
	 * @param paths the paths for this path node. Must be non-null and non-empty.
	 * @throws NullPointerException     if {@code paths} is null.
	 * @throws IllegalArgumentException if {@code paths} is empty.
	 */
	PathNode(final ImmutableList<Path> paths) {
		checkNotNull(paths);
		checkArgument(!paths.isEmpty(), "The list of paths cannot be empty.");

		this.paths = paths;
		this.firstPath = paths.get(0);
	}

	/**
	 * Provides the {@link Path} of the path node. This method must be called only when it is expected to have only a single path in the path
	 * node.
	 *
	 * @return The single path.
	 * @throws IllegalStateException if the path node contains multiple paths.
	 */
	public Path getPath() {
		checkState(paths.size() == 1, "PathNode is expected to contain exactly one path. [size: %s]", paths.size());
		return firstPath;
	}

	/**
	 * Provides a list of {@link Path} for path node build on regex name.
	 *
	 * @return The list of paths.
	 */
	public ImmutableList<Path> getRegexPaths() {
		return paths;
	}

}
