package com.madrassa.auth.client;

/** Nombre d'images et de justificatifs PDF d'une structure (fourni par media-service). */
public record MediaSummary(long imageCount, long documentCount) {
}