const providers = [
  {
    id: 'local',
    name: 'Local / self-hosted',
    capabilities: ['text', 'image', 'speech', 'video'],
    availability: 'planned',
    requiresCredentials: false,
    notes: 'Adapter interface reserved for a locally hosted engine. No engine is bundled or started yet.',
  },
  {
    id: 'openai-compatible',
    name: 'OpenAI-compatible API',
    capabilities: ['text', 'image', 'speech'],
    availability: 'planned',
    requiresCredentials: true,
    notes: 'Server-side adapter planned. No endpoint, account, or paid API is configured.',
  },
  {
    id: 'youtube',
    name: 'YouTube Data API',
    capabilities: ['channel', 'upload', 'analytics'],
    availability: 'planned',
    requiresCredentials: true,
    notes: 'OAuth and owner-approved publishing are not implemented.',
  },
]

export function listProviders() {
  return providers.map(({ id, name, capabilities, availability, requiresCredentials, notes }) => ({
    id, name, capabilities, availability, requiresCredentials, notes,
  }))
}
