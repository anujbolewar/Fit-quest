import { Elysia, t } from 'elysia'
import type { ContractService } from '../services/contract.service'
import { graphService } from '../services/graph.service'
import { getCache, setCache, invalidateCachePattern } from '../lib/redis'

// ---------------------------------------------------------------------------
// On-chain fallback scan (used when no subgraph is deployed).
// Token IDs are sequential from 1, so probe upward and stop after a run of
// misses. Results are enriched with rarity for filtering/sorting.
// ---------------------------------------------------------------------------
async function scanActiveListingsOnChain(
  contractService: ContractService,
  skip: number,
  take: number,
  rarity: number | undefined,
  sort: string,
): Promise<any[]> {
  const found: any[] = []
  let consecutiveMisses = 0
  // Scan a bit beyond the page so rarity filter + skip still have candidates
  for (let id = 1; id <= 500 && found.length < skip + take + 20 && consecutiveMisses < 10; id++) {
    try {
      const [listing, token] = await Promise.all([
        contractService.getListing(BigInt(id)),
        contractService.getTokenData(BigInt(id)).catch(() => null),
      ])
      if (listing?.active) {
        consecutiveMisses = 0
        found.push({ ...listing, rarity: token?.rarity ?? 0 })
      } else {
        consecutiveMisses++
      }
    } catch {
      consecutiveMisses++
    }
  }
  let out = rarity !== undefined ? found.filter((l) => l.rarity === rarity) : found
  if (sort === 'price_asc') out = [...out].sort((a, b) => (a.price < b.price ? -1 : 1))
  else if (sort === 'price_desc') out = [...out].sort((a, b) => (a.price > b.price ? -1 : 1))
  else out = [...out].sort((a, b) => (a.tokenId > b.tokenId ? -1 : 1)) // newest first
  return out.slice(skip, skip + take)
}

export const marketplaceRoutes = (contractService: ContractService) => new Elysia({ prefix: '/marketplace', tags: ['marketplace'] })

  // GET /marketplace/listings?skip=0&take=20 — all active listings (paginated)
  .get(
    '/listings',
    async ({ query, status }) => {
      try {
        const skip = Number(query.skip ?? 0)
        const take = Math.min(Number(query.take ?? 20), 100)
        const rarity = query.rarity !== undefined ? Number(query.rarity) : undefined
        const sort = query.sort ? String(query.sort) : 'createdAt'

        const cacheKey = `listings:active:${skip}:${take}:${rarity ?? 'all'}:${sort}`
        const cached = await getCache<any[]>(cacheKey)
        if (cached) {
          return { success: true, data: cached }
        }

        let listings: any[]
        try {
          // Primary: indexed subgraph (fast, supports paging/sort)
          listings = await graphService.getActiveListings(skip, take, rarity, sort)
        } catch {
          // Fallback: probe contracts directly (no subgraph deployed).
          // Scans token IDs until enough actives found or IDs run dry.
          listings = await scanActiveListingsOnChain(
            contractService, skip, take, rarity, sort,
          )
        }

        const responseData = listings.map((l) => ({
          ...l,
          tokenId: l.tokenId.toString(),
          price: l.price.toString(),
        }))

        // Cache for 30 seconds
        await setCache(cacheKey, responseData, 30)

        return {
          success: true,
          data: responseData,
        }
      } catch {
        return status(500, { success: false, message: 'Failed to fetch listings' })
      }
    },
    {
      query: t.Object({
        skip: t.Optional(t.String()),
        take: t.Optional(t.String()),
        rarity: t.Optional(t.String()),
        sort: t.Optional(t.String()),
      }),
      detail: { summary: 'Get all active marketplace listings (paginated, cached)' },
    }
  )

  // POST /marketplace/webhook — receive events to invalidate cache
  .post(
    '/webhook',
    async ({ body, status }) => {
      try {
        const { event } = body as { event: string }
        if (['Listed', 'Sold', 'Cancelled'].includes(event)) {
          await invalidateCachePattern('listings:active:*')
        }
        return { success: true }
      } catch {
        return status(500, { success: false, message: 'Failed to process webhook' })
      }
    },
    {
      body: t.Object({
        event: t.String()
      }),
      detail: { summary: 'Webhook to invalidate active listings cache' },
    }
  )

  // GET /marketplace/listings/:tokenId — single listing
  .get(
    '/listings/:tokenId',
    async ({ params, status }) => {
      try {
        const tokenId = BigInt(params.tokenId)
        const listing = await contractService.getListing(tokenId)

        if (!listing.active) {
          return status(404, { success: false, message: 'No active listing for this token' })
        }

        return {
          success: true,
          data: {
            ...listing,
            tokenId: listing.tokenId.toString(),
            price: listing.price.toString(),
          },
        }
      } catch {
        return status(404, { success: false, message: 'Listing not found' })
      }
    },
    {
      params: t.Object({ tokenId: t.String() }),
      detail: { summary: 'Get active listing for a specific token' },
    }
  )

  // GET /marketplace/history/:tokenId — sale history from The Graph
  .get(
    '/history/:tokenId',
    async ({ params, status }) => {
      try {
        const tokenId = BigInt(params.tokenId)
        const history = await graphService.getTokenHistory(tokenId)

        return {
          success: true,
          data: history.map((h) => ({
            ...h,
            price: h.price.toString(),
          })),
        }
      } catch {
        return status(500, { success: false, message: 'Failed to fetch token history' })
      }
    },
    {
      params: t.Object({ tokenId: t.String() }),
      detail: { summary: 'Get sale and listing history for a token from The Graph' },
    }
  )
