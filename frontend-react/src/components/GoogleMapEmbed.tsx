import React from 'react';
import { ExternalLink, MapPin, Navigation } from 'lucide-react';

interface GoogleMapEmbedProps {
  name: string;
  address?: string | null;
  city?: string | null;
  province?: string | null;
  region?: string | null;
  latitude?: number | null;
  longitude?: number | null;
  heightClass?: string;
}

const GOOGLE_MAPS_API_KEY = import.meta.env.VITE_GOOGLE_MAPS_API_KEY as string | undefined;

/**
 * Construit la requete de localisation Google Maps :
 * - priorite aux coordonnees GPS (latitude, longitude) si renseignees,
 * - sinon adresse postale complete (adresse, ville, province, region, Maroc).
 */
export function buildGoogleMapsQuery(props: Pick<GoogleMapEmbedProps, 'name' | 'address' | 'city' | 'province' | 'region' | 'latitude' | 'longitude'>): string {
  if (
    typeof props.latitude === 'number' &&
    typeof props.longitude === 'number' &&
    !Number.isNaN(props.latitude) &&
    !Number.isNaN(props.longitude)
  ) {
    return `${props.latitude},${props.longitude}`;
  }
  const parts = [
    props.address?.trim() ? props.address.trim() : props.name?.trim(),
    props.city?.trim(),
    props.province?.trim(),
    props.region?.trim(),
    'Maroc',
  ].filter(Boolean);
  return parts.join(', ');
}

export function buildGoogleMapsOpenUrl(query: string): string {
  return `https://www.google.com/maps/search/?api=1&query=${encodeURIComponent(query)}`;
}

export function buildGoogleMapsDirectionsUrl(query: string): string {
  return `https://www.google.com/maps/dir/?api=1&destination=${encodeURIComponent(query)}`;
}

/**
 * Carte Google Maps interactive :
 * utilise l'API officielle Google Maps Embed v1 si VITE_GOOGLE_MAPS_API_KEY est definie,
 * sinon l'integration Google Maps Embed sans cle (fonctionnelle immediatement).
 */
export const GoogleMapEmbed: React.FC<GoogleMapEmbedProps> = ({
  name,
  address,
  city,
  province,
  region,
  latitude,
  longitude,
  heightClass = 'h-72',
}) => {
  const query = buildGoogleMapsQuery({ name, address, city, province, region, latitude, longitude });
  const encoded = encodeURIComponent(query);
  const embedUrl = GOOGLE_MAPS_API_KEY
    ? `https://www.google.com/maps/embed/v1/place?key=${encodeURIComponent(GOOGLE_MAPS_API_KEY)}&q=${encoded}&language=fr&zoom=15`
    : `https://maps.google.com/maps?q=${encoded}&hl=fr&z=15&ie=UTF8&iwloc=&output=embed`;

  const displayAddress = [address, city, province, region].filter((v) => v && v.trim()).join(', ');

  return (
    <div className="overflow-hidden rounded-xl border border-slate-200 bg-white">
      <div className="flex flex-wrap items-center justify-between gap-2 border-b border-slate-100 bg-slate-50 px-4 py-2.5 text-xs">
        <div className="flex items-center gap-2 text-slate-700">
          <MapPin className="h-4 w-4 shrink-0 text-emerald-600" />
          <span className="font-medium">{displayAddress || 'Maroc'}</span>
          {typeof latitude === 'number' && typeof longitude === 'number' && (
            <span className="rounded bg-emerald-50 px-1.5 py-0.5 text-[10px] font-medium text-emerald-700">
              GPS : {latitude.toFixed(4)}, {longitude.toFixed(4)}
            </span>
          )}
        </div>
        <div className="flex flex-wrap items-center gap-2">
          <a
            href={buildGoogleMapsOpenUrl(query)}
            target="_blank"
            rel="noreferrer"
            className="inline-flex items-center gap-1 rounded-lg border border-slate-200 bg-white px-2.5 py-1 text-[11px] font-semibold text-slate-700 hover:bg-slate-100"
          >
            <ExternalLink className="h-3 w-3 text-emerald-600" />
            Ouvrir Google Maps
          </a>
          <a
            href={buildGoogleMapsDirectionsUrl(query)}
            target="_blank"
            rel="noreferrer"
            className="inline-flex items-center gap-1 rounded-lg bg-emerald-600 px-2.5 py-1 text-[11px] font-semibold text-white hover:bg-emerald-700"
          >
            <Navigation className="h-3 w-3" />
            Itinéraire
          </a>
        </div>
      </div>

      <iframe
        title={`Localisation Google Maps de ${name}`}
        src={embedUrl}
        loading="lazy"
        referrerPolicy="no-referrer-when-downgrade"
        allowFullScreen
        className={`w-full border-0 ${heightClass}`}
      />
    </div>
  );
};
