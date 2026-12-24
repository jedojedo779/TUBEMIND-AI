// Hosted video processing was removed from the free browser-local edition.
export const VIDEO_STUDIO_ENDPOINT = null;

const disabled = () => {
  throw new Error("Hosted video processing is disabled. Use the local free video studio in your browser.");
};

export function createVideoStudioService() {
  return {
    ensureSchema: disabled,
    createUpload: disabled,
    storeUpload: disabled,
    quote: disabled,
    start: disabled,
    poll: disabled,
    subtitles: disabled
  };
}
