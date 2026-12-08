'use client';

import { useState, useMemo, useRef, useEffect } from 'react';
import Map, { Source, Layer, Marker } from 'react-map-gl/maplibre';
import { LocateFixed } from 'lucide-react';

import { getCurrentUser } from '@/lib/auth';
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

export default function MapView({ data, showFilter = false }) {
  const user = getCurrentUser();

  // Territory filter chips — default: only mine
  const [filter, setFilter] = useState(user?._id ? 'mine' : 'all');

  const filteredData = useMemo(() => {
    if (!showFilter || !data?.features) return data;
    const mine = String(user?._id || 'unauthenticated_user');
    const feats = data.features.filter((f) => {
      const owner = String(f.properties?.ownerId ?? '');
      if (filter === 'mine') return owner === mine;
      if (filter === 'theirs') return owner !== 'neutral' && owner !== mine;
      if (filter === 'captured') return owner !== 'neutral';
      return true; // all
    });
    return { ...data, features: feats };
  }, [data, filter, showFilter, user?._id]);

  // Controlled camera + user location (fixes hardcoded-city map)
  const mapRef = useRef(null);
  const fittedRef = useRef(false);
  const [viewState, setViewState] = useState(FALLBACK_CENTER);
  const [userLocation, setUserLocation] = useState(null);

  // 1) Fit the camera to the visible (filtered) data bounds.
  // Re-fits whenever the filter changes; skips when the filter is empty
  // so geolocation/fallback can take over instead.
  useEffect(() => {
    if (!filteredData?.features?.length) return;
    const bounds = getBounds(filteredData);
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
  }, [filteredData]);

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

  // "Go to my location" button — flies the camera to live GPS fix
  const flyToUser = () => {
    if (!('geolocation' in navigator)) return;
    navigator.geolocation.getCurrentPosition(
      (pos) => {
        const { latitude, longitude } = pos.coords;
        setUserLocation({ latitude, longitude });
        const map = mapRef.current?.getMap?.();
        if (map) {
          map.flyTo({ center: [longitude, latitude], zoom: 14, duration: 1200 });
        } else {
          setViewState({ latitude, longitude, zoom: 14 });
        }
      },
      () => { /* denied/unavailable -> stay put */ },
      { enableHighAccuracy: true, timeout: 8000, maximumAge: 60000 }
    );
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
        
        {filteredData &&
        <Source id="territories" type="geojson" data={filteredData}>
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

      {/* Territory filter chips */}
      {showFilter &&
      <div className="absolute top-3 left-3 z-10 flex gap-2">
          {[['mine', 'Mine'], ['theirs', 'Theirs'], ['captured', 'Captured'], ['all', 'All']].map(([value, label]) =>
        <button
          key={value}
          onClick={() => setFilter(value)}
          className={`px-3 py-1.5 rounded-full text-xs font-medium transition-all backdrop-blur-sm border ${
          filter === value ?
          'bg-brand text-white border-brand shadow-[0_0_12px_rgba(252,76,2,0.4)]' :
          'bg-black/50 text-text-secondary border-[#2a2a2a] hover:text-white'}`}>
              {label}
            </button>
        )}
        </div>
      }

      {/* Go to my location */}
      <button
        onClick={flyToUser}
        title="Go to my location"
        className="absolute bottom-6 right-3 z-10 w-10 h-10 rounded-full bg-black/60 backdrop-blur-sm border border-[#2a2a2a] text-white flex items-center justify-center hover:bg-brand hover:border-brand transition-all shadow-lg">
        <LocateFixed className="w-5 h-5" />
      </button>
    </div>);

}