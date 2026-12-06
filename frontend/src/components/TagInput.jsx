import { useState, useRef, useEffect } from 'react';
import { Box, HStack, Input, Tag, TagCloseButton, TagLabel, Wrap, WrapItem } from '@chakra-ui/react';
import { authFetch } from '../utils/api';

function TagInput({ value, onChange, suggestionsUrl = '/api/tags' }) {
    const [text, setText] = useState('');
    const [suggestions, setSuggestions] = useState([]);
    const [showSuggestions, setShowSuggestions] = useState(false);
    const debounceRef = useRef(null);
    const inputRef = useRef(null);

    useEffect(() => {
        const q = text.trim();
        if (!q) { setSuggestions([]); return; }
        clearTimeout(debounceRef.current);
        debounceRef.current = setTimeout(() => {
            authFetch(`${suggestionsUrl}?q=${encodeURIComponent(q)}`)
                .then(r => r.json())
                .then(data => setSuggestions(Array.isArray(data)
                    ? data.filter(s => !value.some(v => v.toLowerCase() === s.toLowerCase()))
                    : []))
                .catch(() => setSuggestions([]));
        }, 200);
        return () => clearTimeout(debounceRef.current);
    }, [text, suggestionsUrl, value]);

    const addTag = (name) => {
        const trimmed = name.trim();
        if (!trimmed) return;
        if (!value.some(v => v.toLowerCase() === trimmed.toLowerCase())) {
            onChange([...value, trimmed]);
        }
        setText('');
        setSuggestions([]);
    };

    const removeTag = (name) => onChange(value.filter(v => v !== name));

    const handleKeyDown = (e) => {
        if (e.key === 'Enter' || e.key === ',') {
            e.preventDefault();
            addTag(text);
        } else if (e.key === 'Backspace' && !text && value.length > 0) {
            removeTag(value[value.length - 1]);
        }
    };

    return (
        <Box>
            <Wrap spacing={1} mb={value.length > 0 ? 2 : 0}>
                {value.map(v => (
                    <WrapItem key={v}>
                        <Tag size="sm" variant="subtle" colorScheme="purple">
                            <TagLabel>{v}</TagLabel>
                            <TagCloseButton onClick={() => removeTag(v)} />
                        </Tag>
                    </WrapItem>
                ))}
            </Wrap>
            <Box position="relative">
                <Input
                    ref={inputRef}
                    size="sm"
                    value={text}
                    onChange={e => setText(e.target.value)}
                    onKeyDown={handleKeyDown}
                    onFocus={() => setShowSuggestions(true)}
                    onBlur={() => setTimeout(() => setShowSuggestions(false), 150)}
                    placeholder="e.g. soup — press Enter to add"
                />
                {showSuggestions && suggestions.length > 0 && (
                    <Box
                        position="absolute"
                        top="100%"
                        left={0}
                        right={0}
                        bg="white"
                        border="1px"
                        borderColor="gray.200"
                        borderRadius="md"
                        shadow="sm"
                        zIndex={10}
                        maxH="150px"
                        overflowY="auto"
                    >
                        {suggestions.map(s => (
                            <HStack
                                key={s}
                                px={3}
                                py={1}
                                fontSize="sm"
                                cursor="pointer"
                                _hover={{ bg: 'gray.50' }}
                                onMouseDown={() => addTag(s)}
                            >
                                <Box>{s}</Box>
                            </HStack>
                        ))}
                    </Box>
                )}
            </Box>
        </Box>
    );
}

export default TagInput;
