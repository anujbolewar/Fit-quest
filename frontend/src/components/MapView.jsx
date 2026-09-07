'use client';

import { useState, useMemo, useRef, useEffect } from 'react';
import Map, { Source, Layer, Marker } from 'react-map-gl/maplibre';

import { getUser } from '@/lib/auth';
import 'maplibre-gl/dist/maplibre-gl.css';





// Fallback center (used only if geolocation is unavailable/denied
// and there is no data to fit bounds to)
const FALLBACK_CENTER = {
  latitude: 30.3165,
  longitude: 78.0322,
  zoom: 12.5
};

// Collect all [lng, lat] positions from any GeoJSON geometry
const collectPositions = (geometry, out) => {
  if (!geometry?.coordinates) return;
  const walk = (coords) => {
    if (typeof coords[0] === 'number') out.push(coords);
    else coords.forEach(walk);
  };
  walk(geometry.coordinates);
};

// Bounding box [[minLng, minLat], [maxLng, maxLat]] for a FeatureCollection
const getBounds = (fc) => {
  const positions = [];
  (fc.features || []).forEach(f => collectPositions(f.geometry, positions));
  if (!positions.length) return null;
  let minLng = Infinity, minLat = Infinity, maxLng = -Infinity, maxLat = -Infinity;
  positions.forEach(([lng, lat]) => {
    if (lng < minLng) minLng = lng;
    if (lat < minLat) minLat = lat;
    if (lng > maxLng) maxLng = lng;
    if (lat > maxLat) maxLat = lat;
  });
  return [[minLng, minLat], [maxLng, maxLat]];
};

// Free Dark Matter style from CARTO
const CARTO_DARK_MATTER = 'https://basemaps.cartocdn.com/gl/dark-matter-gl-style/style.json';

export default function MapView({ data }) {
  const user = getUser();

  // Controlled camera + user location (fixes hardcoded-city map)
  const mapRef = useRef(null);
  const fittedRef = useRef(false);
  const [viewState, setViewState] = useState(FALLBACK_CENTER);
  const [userLocation, setUserLocation] = useState(null);

  // 1) If data has features, fit the camera to the data bounds once
  useEffect(() => {
    if (!data?.features?.length || fittedRef.current) return;
    const bounds = getBounds(data);
    if (!bounds) return;
    fittedRef.current = true;
    const map = mapRef.current?.getMap?.();
    if (map) {
      map.fitBounds(bounds, { padding: 40, duration: 1000 });
    } else {
      const [[minLng, minLat], [maxLng, maxLat]] = bounds;
      setViewState({
        latitude: (minLat + maxLat) / 2,
        longitude: (minLng + maxLng) / 2,
        zoom: 13
      });
    }
  }, [data]);

  // 2) Center on the user's real location (if data didn't already set the view)
  useEffect(() => {
    if (!('geolocation' in navigator)) return;
    navigator.geolocation.getCurrentPosition(
      (pos) => {
        const { latitude, longitude } = pos.coords;
        setUserLocation({ latitude, longitude });
        if (!fittedRef.current) {
          fittedRef.current = true;
          setViewState({ latitude, longitude, zoom: 14 });
        }
      },
      () => { /* denied/unavailable -> stay on data bounds or fallback */ },
      { enableHighAccuracy: true, timeout: 8000, maximumAge: 60000 }
    );
  }, []);

  // Selected polygon for popup
  const [hoverInfo, setHoverInfo] = useState(null);

  // Dynamic styling based on owner and health
  const fillLayerStyle = useMemo(() => ({
    id: 'territories-fill',
    type: 'fill',
    paint: {
      'fill-color': [
      'match',
      ['to-string', ['get', 'ownerId']],
      user?._id || 'unauthenticated_user', '#FC4C02', // User's territory: Brand Orange
      'neutral', '#6b7280', // Unclaimed territory: Grey
      '#3b82f6' // Enemy territory: Blue
      ],
      'fill-opacity': [
      'case',
      ['==', ['get', 'ownerId'], 'neutral'], 0.15, // Neutral: subtle grey
      ['interpolate', ['linear'], ['get', 'health'],
      0, 0.1, // Health 0 -> 10% opacity (decaying)
      100, 0.6 // Health 100 -> 60% opacity (healthy)
      ]]

    }
  }), [user?._id]);

  const lineLayerStyle = {
    id: 'territories-line',
    type: 'line',
    paint: {
      'line-color': [
      'match',
      ['to-string', ['get', 'ownerId']],
      user?._id || 'unauthenticated_user', '#FF6A28', // Brighter orange border for user
      'neutral', '#4b5563', // Subtle grey border for unclaimed
      '#60a5fa' // Brighter blue border for enemy
      ],
      'line-width': [
      'case',
      ['==', ['get', 'ownerId'], 'neutral'], 0.5, // Thinner border for neutral
      2 // Normal border for owned
      ],
      'line-opacity': [
      'case',
      ['==', ['get', 'ownerId'], 'neutral'], 0.3, // Very subtle for neutral
      0.8 // Normal for owned
      ]
    }
  };

  const onHover = (event) => {
    const { features, point: { x, y } } = event;
    const hoveredFeature = features && features[0];

    // Valid feature, update hover state
    if (hoveredFeature && hoveredFeature.properties?.h3Index) {
      setHoverInfo({ feature: hoveredFeature, x, y });
    } else {
      setHoverInfo(null);
    }
  };

  return (
    <div className="w-full h-full relative cursor-crosshair">
      <Map
        ref={mapRef}
        {...viewState}
        onMove={(e) => setViewState(e.viewState)}
        mapStyle={CARTO_DARK_MATTER}
        interactiveLayerIds={['territories-fill']}
        onMouseMove={onHover}
        onMouseLeave={() => setHoverInfo(null)}>

        {userLocation &&
        <Marker latitude={userLocation.latitude} longitude={userLocation.longitude} anchor="center">
            <div className="w-4 h-4 rounded-full bg-brand border-2 border-white shadow-[0_0_12px_#FC4C02]" title="You are here" />
          </Marker>
        }
        
        {data &&
        <Source id="territories" type="geojson" data={data}>
            {/* @ts-ignore */}
            <Layer {...fillLayerStyle} />
            {/* @ts-ignore */}
            <Layer {...lineLayerStyle} />
          </Source>
        }

        {hoverInfo && hoverInfo.feature.properties &&
        <div
          className="absolute z-50 pointer-events-none transform -translate-x-1/2 -translate-y-[calc(100%+16px)]"
          style={{ left: hoverInfo.x, top: hoverInfo.y }}>
          
            <div className="bg-[#141414]/90 backdrop-blur-md border border-[#2a2a2a] shadow-xl rounded-xl p-4 min-w-[200px] animate-fade-in-up" style={{ animationDuration: '0.2s' }}>
              <div className="text-xs text-text-secondary uppercase tracking-wider font-semibold mb-2 flex items-center gap-2">
                <div className={`w-2 h-2 rounded-full ${
              hoverInfo.feature.properties.ownerId === 'neutral' ?
              'bg-gray-500 shadow-[0_0_8px_#6b7280]' :
              hoverInfo.feature.properties.ownerId === user?._id ?
              'bg-brand shadow-[0_0_8px_#FC4C02]' :
              'bg-blue-500 shadow-[0_0_8px_#3b82f6]'}`
              } />
                {hoverInfo.feature.properties.ownerId === 'neutral' ?
              'Unclaimed Territory' :
              hoverInfo.feature.properties.ownerId === user?._id ?
              'Your Territory' :
              'Enemy Territory'}
              </div>
              
              <div className="space-y-1">
                <p className="text-white font-medium">
                  {hoverInfo.feature.properties.ownerId === 'neutral' ?
                'Run here to claim it!' :
                hoverInfo.feature.properties.ownerId === user?._id ?
                'Captured by You' :
                `Captured by ${hoverInfo.feature.properties.ownerName}`}
                </p>
                
                {hoverInfo.feature.properties.ownerId !== 'neutral' &&
              <>
                    <div className="flex items-center justify-between text-sm mt-3 pt-3 border-t border-[#2a2a2a]">
                      <span className="text-text-secondary">Health</span>
                      <span className={`font-semibold ${
                  hoverInfo.feature.properties.health > 50 ? 'text-emerald-400' : 'text-amber-400'}`
                  }>
                        {hoverInfo.feature.properties.health}%
                      </span>
                    </div>
                    
                    <div className="flex items-center justify-between text-sm">
                      <span className="text-text-secondary">Status</span>
                      <span className="text-white capitalize truncate w-24 text-right">
                        {hoverInfo.feature.properties.decayStatus}
                      </span>
                    </div>
                  </>
              }
              </div>
            </div>
            
            {/* Triangle pointer */}
            <div className="absolute left-1/2 bottom-[-8px] -translate-x-1/2 border-[8px] border-transparent border-t-[#2a2a2a]" />
            <div className="absolute left-1/2 bottom-[-7px] -translate-x-1/2 border-[7px] border-transparent border-t-[#141414]/90" />
          </div>
        }
      </Map>
    </div>);

}