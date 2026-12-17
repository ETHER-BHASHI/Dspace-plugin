/**
 * The contents of this file are subject to the license and copyright
 * detailed in the LICENSE and NOTICE files at the root of the source
 * tree and available online at
 *
 * http://www.dspace.org/license/
 */
package org.dspace.discovery.semantic;

/**
 * Search hit DTO returned by {@link HybridSemanticSearchService}.
 */
public class SemanticSearchHit {

    private final String uniqueId;
    private String handle;
    private String title;
    private Double semanticScore;
    private Double lexicalScore;
    private Integer semanticRank;
    private Integer lexicalRank;
    private double rrfScore;

    public SemanticSearchHit(String uniqueId) {
        this.uniqueId = uniqueId;
    }

    public String getUniqueId() {
        return uniqueId;
    }

    public String getHandle() {
        return handle;
    }

    public void setHandle(String handle) {
        this.handle = handle;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public Double getSemanticScore() {
        return semanticScore;
    }

    public void setSemanticScore(Double semanticScore) {
        this.semanticScore = semanticScore;
    }

    public Double getLexicalScore() {
        return lexicalScore;
    }

    public void setLexicalScore(Double lexicalScore) {
        this.lexicalScore = lexicalScore;
    }

    public Integer getSemanticRank() {
        return semanticRank;
    }

    public void setSemanticRank(Integer semanticRank) {
        this.semanticRank = semanticRank;
    }

    public Integer getLexicalRank() {
        return lexicalRank;
    }

    public void setLexicalRank(Integer lexicalRank) {
        this.lexicalRank = lexicalRank;
    }

    public double getRrfScore() {
        return rrfScore;
    }

    public void setRrfScore(double rrfScore) {
        this.rrfScore = rrfScore;
    }
}
