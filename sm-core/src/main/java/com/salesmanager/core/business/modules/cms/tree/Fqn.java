package com.salesmanager.core.business.modules.cms.tree;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Fully qualified name of a node in the {@link TreeCache}, e.g. <code>/DEFAULT/products/SKU1</code>.
 *
 * <p>Replacement for <code>org.infinispan.tree.Fqn</code>: the infinispan-tree module was discontinued
 * after Infinispan 10 and is not available for Jakarta EE / Infinispan 14+.
 */
public final class Fqn {

  public static final String SEPARATOR = "/";

  public static final Fqn ROOT = new Fqn(Collections.<String>emptyList());

  private final List<String> elements;

  private Fqn(List<String> elements) {
    this.elements = Collections.unmodifiableList(elements);
  }

  public static Fqn fromString(String path) {
    if (path == null || path.isEmpty() || SEPARATOR.equals(path)) {
      return ROOT;
    }
    List<String> parts = new ArrayList<>();
    for (String part : path.split(SEPARATOR)) {
      if (!part.isEmpty()) {
        parts.add(part);
      }
    }
    return new Fqn(parts);
  }

  public boolean isRoot() {
    return elements.isEmpty();
  }

  public int size() {
    return elements.size();
  }

  /** Parent of this Fqn, or the root for first level Fqns. */
  public Fqn getParent() {
    if (elements.size() <= 1) {
      return ROOT;
    }
    return new Fqn(new ArrayList<>(elements.subList(0, elements.size() - 1)));
  }

  @Override
  public boolean equals(Object o) {
    return o instanceof Fqn && elements.equals(((Fqn) o).elements);
  }

  @Override
  public int hashCode() {
    return Objects.hash(elements);
  }

  @Override
  public String toString() {
    if (elements.isEmpty()) {
      return SEPARATOR;
    }
    StringBuilder sb = new StringBuilder();
    for (String element : elements) {
      sb.append(SEPARATOR).append(element);
    }
    return sb.toString();
  }
}
