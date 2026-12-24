package fr.nolimbsleft.client.render;

import org.joml.Vector3fc;

/**
 * One face of a model box, as each generation's {@code ModelGeometry} reads it: its corners, each
 * {@code {x, y, z, u, v}} (model pixels, in the part's space; texture coordinates from 0 to 1), and its
 * normal.
 */
public record ModelFace(float[][] corners, Vector3fc normal) {}
