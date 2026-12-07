import { useCallback, useEffect, useRef, useState } from "react";
import { api } from "./api.js";

export function useResource(path) {
  const [state, setState] = useState({ data: null, loading: true, error: "" });
  const current = useRef(null);
  const refresh = useCallback(async () => {
    current.current?.abort();
    const controller = new AbortController();
    current.current = controller;
    setState((value) => ({ ...value, loading: true, error: "" }));
    try {
      const data = await api(path, { signal: controller.signal });
      if (!controller.signal.aborted)
        setState({ data, loading: false, error: "" });
    } catch (error) {
      if (!controller.signal.aborted)
        setState((value) => ({
          ...value,
          loading: false,
          error: error.message,
        }));
    }
  }, [path]);
  useEffect(() => {
    refresh();
    return () => current.current?.abort();
  }, [refresh]);
  return { ...state, refresh };
}
